package com.datastraw.roster.service;

import com.datastraw.roster.entity.*;
import com.datastraw.roster.enums.EntryStatus;
import com.datastraw.roster.enums.LeaveType;
import com.datastraw.roster.generation.GenerationConflict;
import com.datastraw.roster.generation.GenerationInput;
import com.datastraw.roster.generation.GenerationResult;
import com.datastraw.roster.logic.CoverageCalculator;
import com.datastraw.roster.logic.CoverageContext;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * Builds a monthly roster with a deterministic greedy algorithm.
 *
 * 1. Fixed statuses : leaves, comp-offs, locked manual edits, and days when all
 * of an employee's
 * processes are closed (public holiday, or a closed Sunday = weekly off).
 * 2. Repair gaps : where leaves leave a process short, assign a backup
 * ("cover").
 * 3. Weekly offs : week by week, hardest employees first (sole resources),
 * floaters last.
 * Try the preferred day, then the least crowded day. A day is accepted only if
 * every process the employee works still meets its minimum, using backups if
 * needed.
 * 4. Final check : repair anything still short.
 * 5. Everything else : WORK.
 *
 * Mandatory coverage always beats preferences. Whatever cannot be solved is
 * returned as a
 * GenerationConflict with the reason; nothing is hidden.
 *
 * Assumptions (also listed in the README):
 * - Any non-working day in a week (weekly off, leave, holiday, closed Sunday)
 * satisfies the weekly-off need.
 * - Partial weeks at the month edges get a weekly off only when they have at
 * least 5 days.
 * - A backup covers at most one brand per day (several processes of that brand
 * are fine).
 * - Backups who have their own open processes help only if those processes stay
 * covered without them.
 * - Comp-off earning on holidays is not automated.
 */
@Component
public class RosterGenerationService {

    static final int MAX_BRANDS_COVERED_PER_DAY = 1;
    static final int MIN_DAYS_FOR_PARTIAL_WEEK_OFF = 5;

    private final CoverageCalculator calc;

    public RosterGenerationService(CoverageCalculator calc) {
        this.calc = calc;
    }

    public GenerationResult generate(GenerationInput input, CoverageContext ctx) {
        return new Run(input, ctx).execute();
    }

    private record Cover(BrandProcess process, Employee employee, LocalDate date) {
    }

    /** All the working state of one generation. */
    private final class Run {
        final GenerationInput in;
        final CoverageContext ctx;
        final List<LocalDate> days = new ArrayList<>();
        final List<Employee> emps;
        final Set<Long> activeIds = new HashSet<>();

        final Map<Long, List<BrandProcess>> primaryProcs = new HashMap<>(); // employee -> processes
        final Map<Long, List<BrandProcess>> backupProcs = new HashMap<>();
        final Map<Long, List<Employee>> primaryEmps = new HashMap<>(); // process -> employees
        final Map<Long, List<Employee>> backupEmps = new HashMap<>();

        /**
         * employee -> date -> status. A missing value means "not decided yet" (treated
         * as WORK).
         */
        final Map<Long, Map<LocalDate, EntryStatus>> status = new HashMap<>();
        final Set<String> locked = new HashSet<>();
        final Map<LocalDate, List<Cover>> covers = new HashMap<>();
        final Map<Long, Integer> coverTotals = new HashMap<>();
        final List<GenerationConflict> conflicts = new ArrayList<>();
        final Set<String> reported = new HashSet<>();

        Run(GenerationInput in, CoverageContext ctx) {
            this.in = in;
            this.ctx = ctx;
            for (LocalDate d = in.from(); !d.isAfter(in.to()); d = d.plusDays(1))
                days.add(d);
            emps = in.employees().stream().filter(e -> e.isActive())
                    .sorted(Comparator.comparing(e -> e.getId())).toList();
            emps.forEach(e -> activeIds.add(e.getId()));
            for (Assignment a : in.assignments()) {
                Employee e = a.getEmployee();
                BrandProcess p = a.getProcess();
                if (a.isPrimary()) {
                    primaryProcs.computeIfAbsent(e.getId(), k -> new ArrayList<>()).add(p);
                    primaryEmps.computeIfAbsent(p.getId(), k -> new ArrayList<>()).add(e);
                } else {
                    backupProcs.computeIfAbsent(e.getId(), k -> new ArrayList<>()).add(p);
                    backupEmps.computeIfAbsent(p.getId(), k -> new ArrayList<>()).add(e);
                }
            }
        }

        GenerationResult execute() {
            applyLockedEntries();
            applyFixedStatuses();
            repairGaps(); // gaps caused by leaves, comp-offs, locked edits
            assignWeeklyOffs();
            repairGaps(); // safety net
            return buildResult();
        }

        // ---------------------------------------------------------------- step 1
        void applyLockedEntries() {
            for (RosterEntry le : in.lockedEntries()) {
                Employee e = le.getEmployee();
                LocalDate d = le.getDate();
                if (!activeIds.contains(e.getId()) || d.isBefore(in.from()) || d.isAfter(in.to()))
                    continue;
                set(e, d, le.getStatus());
                locked.add(key(e, d));
            }
        }

        void applyFixedStatuses() {
            for (Employee e : emps) {
                List<BrandProcess> prim = primaryProcs.getOrDefault(e.getId(), List.of());
                List<BrandProcess> demand = prim.isEmpty() ? backupProcs.getOrDefault(e.getId(), List.of()) : prim;
                for (LocalDate d : days) {
                    if (st(e, d) != null)
                        continue; // locked
                    Optional<LeaveType> abs = calc.absenceOn(e, d, ctx);
                    if (abs.isPresent()) {
                        set(e, d, abs.get() == LeaveType.LEAVE ? EntryStatus.LEAVE : EntryStatus.COMP_OFF);
                        continue;
                    }
                    if (demand.isEmpty())
                        continue;
                    boolean anyOpen = demand.stream().anyMatch(p -> required(p, d) > 0);
                    if (!anyOpen) {
                        if (ctx.isHoliday(d))
                            set(e, d, EntryStatus.HOLIDAY);
                        else if (!prim.isEmpty())
                            set(e, d, EntryStatus.OFF); // closed day = rest day
                    }
                }
            }
        }

        // ---------------------------------------------------------------- step 2 / 4
        void repairGaps() {
            for (LocalDate d : days) {
                for (BrandProcess p : in.processes()) {
                    int req = required(p, d);
                    if (req <= 0)
                        continue;
                    int have = workingCount(p, d);
                    while (have < req) {
                        List<String> whyNot = new ArrayList<>();
                        Employee c = pickCover(p, d, whyNot);
                        if (c == null) {
                            report(d, p, null, gapMessage(p, d, req, have, whyNot));
                            break;
                        }
                        addCover(p, c, d);
                        have++;
                    }
                }
            }
        }

        String gapMessage(BrandProcess p, LocalDate d, int req, int have, List<String> whyNot) {
            String head = label(p) + ", " + fmt(d) + ": needs " + req + ", has " + have + ". ";
            if (primaryEmps.getOrDefault(p.getId(), List.of()).isEmpty()
                    && backupEmps.getOrDefault(p.getId(), List.of()).isEmpty()) {
                return head + "No employee is assigned to this process.";
            }
            if (backupEmps.getOrDefault(p.getId(), List.of()).isEmpty()) {
                return head + "No backup employee is assigned to this process.";
            }
            return head + "No backup is free: " + String.join("; ", whyNot) + ".";
        }

        void report(LocalDate d, BrandProcess p, Employee e, String message) {
            String k = d + "|" + (p == null ? "" : p.getId()) + "|" + (e == null ? "" : e.getId());
            if (reported.add(k)) {
                conflicts.add(
                        new GenerationConflict(d, p == null ? null : p.getId(), e == null ? null : e.getId(), message));
            }
        }

        // ---------------------------------------------------------------- step 3
        void assignWeeklyOffs() {
            List<Employee> order = new ArrayList<>(emps);
            order.sort(Comparator
                    .comparing((Employee e) -> primaryProcs.getOrDefault(e.getId(), List.of()).isEmpty() ? 1 : 0)
                    .thenComparing(e -> -soleCount(e))
                    .thenComparing(e -> e.getId()));

            LocalDate weekStart = in.from().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            for (; !weekStart.isAfter(in.to()); weekStart = weekStart.plusDays(7)) {
                LocalDate ws = weekStart.isBefore(in.from()) ? in.from() : weekStart;
                LocalDate we = weekStart.plusDays(6).isAfter(in.to()) ? in.to() : weekStart.plusDays(6);
                int len = (int) (we.toEpochDay() - ws.toEpochDay()) + 1;
                if (len < 7 && len < MIN_DAYS_FOR_PARTIAL_WEEK_OFF)
                    continue;

                for (Employee e : order) {
                    if (hasRestDay(e, ws, we))
                        continue;
                    List<String> why = new ArrayList<>();
                    boolean done = false;
                    for (LocalDate d : candidateDays(e, ws, we)) {
                        if (tryOff(e, d, why)) {
                            done = true;
                            break;
                        }
                    }
                    if (!done) {
                        String detail = why.isEmpty() ? "no free day in the week"
                                : String.join(" | ", why.subList(0, Math.min(3, why.size())));
                        report(ws, null, e, "No safe weekly off for " + e.getName() + " in the week of " + fmt(ws)
                                + ". " + detail + ".");
                    }
                }
            }
        }

        boolean hasRestDay(Employee e, LocalDate from, LocalDate to) {
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                EntryStatus s = st(e, d);
                if (s != null && s != EntryStatus.WORK)
                    return true;
            }
            return false;
        }

        List<LocalDate> candidateDays(Employee e, LocalDate from, LocalDate to) {
            List<LocalDate> list = new ArrayList<>();
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                if (st(e, d) == null)
                    list.add(d);
            }
            DayOfWeek pref = e.getPreferredWeeklyOff();
            list.sort(Comparator
                    .comparing((LocalDate d) -> pref != null && d.getDayOfWeek() == pref ? 0 : 1) // preference first
                    .thenComparing(this::offCount) // then the least crowded day
                    .thenComparing(d -> d));
            return list;
        }

        /**
         * Try to give e the day off on d. Adds backups if needed; returns false and
         * changes nothing if impossible.
         */
        boolean tryOff(Employee e, LocalDate d, List<String> why) {
            if (brandsCovered(e, d).size() > 0) {
                why.add(fmt(d) + ": already covering another process");
                return false;
            }
            set(e, d, EntryStatus.OFF);
            List<Cover> added = new ArrayList<>();
            for (BrandProcess p : primaryProcs.getOrDefault(e.getId(), List.of())) {
                int req = required(p, d);
                if (req <= 0)
                    continue;
                int have = workingCount(p, d);
                while (have < req) {
                    List<String> whyNot = new ArrayList<>();
                    Employee c = pickCover(p, d, whyNot);
                    if (c == null) {
                        for (Cover x : added)
                            removeCover(x);
                        unset(e, d);
                        String detail = backupEmps.getOrDefault(p.getId(), List.of()).isEmpty()
                                ? "no backup assigned to " + label(p)
                                : label(p) + " would be short (" + String.join("; ", whyNot) + ")";
                        why.add(fmt(d) + ": " + detail);
                        return false;
                    }
                    added.add(addCover(p, c, d));
                    have++;
                }
            }
            return true;
        }

        // ---------------------------------------------------------------- backups
        Employee pickCover(BrandProcess p, LocalDate d, List<String> whyNot) {
            List<Employee> bs = new ArrayList<>(backupEmps.getOrDefault(p.getId(), List.of()));
            bs.sort(Comparator
                    .comparing((Employee b) -> primaryProcs.getOrDefault(b.getId(), List.of()).isEmpty() ? 0 : 1) // floaters
                                                                                                                  // first
                    .thenComparing(b -> coverTotals.getOrDefault(b.getId(), 0)) // spread the load
                    .thenComparing(e -> e.getId()));
            for (Employee b : bs) {
                String reject = rejectReason(b, p, d);
                if (reject == null)
                    return b;
                if (whyNot != null)
                    whyNot.add(b.getName() + " (" + reject + ")");
            }
            return null;
        }

        String rejectReason(Employee b, BrandProcess p, LocalDate d) {
            if (!activeIds.contains(b.getId()))
                return "inactive";
            EntryStatus s = st(b, d);
            if (s != null && s != EntryStatus.WORK)
                return statusText(s);
            for (Cover c : covers.getOrDefault(d, List.of())) {
                if (c.employee().getId().equals(b.getId()) && c.process().getId().equals(p.getId())) {
                    return "already covering this process";
                }
            }
            Set<Long> brands = new HashSet<>(brandsCovered(b, d));
            brands.add(p.getBrand().getId());
            if (brands.size() > MAX_BRANDS_COVERED_PER_DAY)
                return "already covering another brand";

            // Someone with their own work only helps if their own processes stay covered
            // without them.
            for (BrandProcess q : primaryProcs.getOrDefault(b.getId(), List.of())) {
                int req = required(q, d);
                if (req > 0 && workingCount(q, d) - 1 < req)
                    return "needed on " + label(q);
            }
            return null;
        }

        Set<Long> brandsCovered(Employee e, LocalDate d) {
            Set<Long> out = new HashSet<>();
            for (Cover c : covers.getOrDefault(d, List.of())) {
                if (c.employee().getId().equals(e.getId()))
                    out.add(c.process().getBrand().getId());
            }
            return out;
        }

        Cover addCover(BrandProcess p, Employee e, LocalDate d) {
            Cover c = new Cover(p, e, d);
            covers.computeIfAbsent(d, k -> new ArrayList<>()).add(c);
            coverTotals.merge(e.getId(), 1, (current, added) -> current + added);
            return c;
        }

        void removeCover(Cover c) {
            List<Cover> l = covers.get(c.date());
            if (l != null && l.remove(c))
                coverTotals.merge(c.employee().getId(), -1, (current, removed) -> current + removed);
        }

        // ---------------------------------------------------------------- helpers
        EntryStatus st(Employee e, LocalDate d) {
            Map<LocalDate, EntryStatus> m = status.get(e.getId());
            return m == null ? null : m.get(d);
        }

        void set(Employee e, LocalDate d, EntryStatus s) {
            status.computeIfAbsent(e.getId(), k -> new HashMap<>()).put(d, s);
        }

        void unset(Employee e, LocalDate d) {
            Map<LocalDate, EntryStatus> m = status.get(e.getId());
            if (m != null)
                m.remove(d);
        }

        boolean works(Employee e, LocalDate d) {
            EntryStatus s = st(e, d);
            return activeIds.contains(e.getId()) && (s == null || s == EntryStatus.WORK);
        }

        int required(BrandProcess p, LocalDate d) {
            return calc.requiredStaff(p, d, ctx);
        }

        int workingCount(BrandProcess p, LocalDate d) {
            Set<Long> ids = new HashSet<>();
            for (Employee e : primaryEmps.getOrDefault(p.getId(), List.of())) {
                if (works(e, d))
                    ids.add(e.getId());
            }
            for (Cover c : covers.getOrDefault(d, List.of())) {
                if (c.process().getId().equals(p.getId()) && works(c.employee(), d))
                    ids.add(c.employee().getId());
            }
            return ids.size();
        }

        int offCount(LocalDate d) {
            int n = 0;
            for (Employee e : emps) {
                if (st(e, d) == EntryStatus.OFF)
                    n++;
            }
            return n;
        }

        int soleCount(Employee e) {
            int n = 0;
            for (BrandProcess p : primaryProcs.getOrDefault(e.getId(), List.of())) {
                if (primaryEmps.getOrDefault(p.getId(), List.of()).size() == 1)
                    n++;
            }
            return n;
        }

        String key(Employee e, LocalDate d) {
            return e.getId() + "|" + d;
        }

        // ---------------------------------------------------------------- output
        GenerationResult buildResult() {
            List<RosterEntry> entries = new ArrayList<>();
            for (Employee e : emps) {
                for (LocalDate d : days) {
                    EntryStatus s = st(e, d);
                    RosterEntry r = new RosterEntry();
                    r.setEmployee(e);
                    r.setDate(d);
                    r.setStatus(s == null ? EntryStatus.WORK : s);
                    r.setManualEdit(locked.contains(key(e, d)));
                    entries.add(r);
                }
            }
            List<CoverAssignment> out = new ArrayList<>();
            for (LocalDate d : days) {
                List<Cover> list = new ArrayList<>(covers.getOrDefault(d, List.of()));
                list.sort(Comparator.comparing((Cover c) -> c.process().getId())
                        .thenComparing(c -> c.employee().getId()));
                for (Cover c : list) {
                    CoverAssignment ca = new CoverAssignment();
                    ca.setProcess(c.process());
                    ca.setEmployee(c.employee());
                    ca.setDate(d);
                    ca.setNote("Auto-assigned backup");
                    out.add(ca);
                }
            }
            conflicts.sort(Comparator.comparing((GenerationConflict conflict) -> conflict.date())
                    .thenComparing(conflict -> conflict.message()));
            return new GenerationResult(entries, out, conflicts);
        }
    }

    // ---------------------------------------------------------------- static text
    // helpers
    private static String label(BrandProcess p) {
        return p.getBrand().getName() + " " + p.getType();
    }

    private static String fmt(LocalDate d) {
        return d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + d.getDayOfMonth() + " "
                + d.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
    }

    private static String statusText(EntryStatus s) {
        return switch (s) {
            case OFF -> "weekly off";
            case LEAVE -> "on leave";
            case COMP_OFF -> "on comp-off";
            case HOLIDAY -> "public holiday";
            case WORK -> "working";
        };
    }
}