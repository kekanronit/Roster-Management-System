package com.datastraw.roster.validation;

import com.datastraw.roster.entity.*;
import com.datastraw.roster.enums.EntryStatus;
import com.datastraw.roster.enums.LeaveType;
import com.datastraw.roster.logic.CoverageCalculator;
import com.datastraw.roster.logic.CoverageContext;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Checks a roster and lists every problem, with a plain-language explanation.
 *
 * MANDATORY issues (red):
 * - process needs coverage but nobody is assigned / nobody is working / too few
 * are working
 * - an employee is scheduled to work while on approved leave or comp-off
 * - a backup is assigned to cover a day they are not working
 * - a backup covers more than one process on the same day
 * - a full week with no day off
 * PREFERENCE issues (yellow):
 * - preferred weekly-off day not given
 *
 * Pure logic: the same validator is used for the whole roster, after a manual
 * edit,
 * and after a change such as a new leave.
 */
@Component
public class RosterValidator {

  static final int MAX_COVERS_PER_DAY = 1;

  private static final Comparator<ValidationIssue> ORDER = Comparator
      .comparing((ValidationIssue i) -> i.severity().ordinal())
      .thenComparing(i -> i.date(), Comparator.nullsLast(Comparator.naturalOrder()))
      .thenComparing(i -> i.brandName() == null ? "" : i.brandName())
      .thenComparing(i -> i.message());

  private final CoverageCalculator calc;

  public RosterValidator(CoverageCalculator calc) {
    this.calc = calc;
  }

  public ValidationResult validate(RosterData data, CoverageContext ctx) {
    Index ix = new Index(data);
    List<ValidationIssue> issues = new ArrayList<>();
    checkCoverage(data, ctx, ix, issues);
    checkScheduledDuringAbsence(data, ctx, issues);
    checkCovers(data, ix, issues);
    checkWeeklyOffs(data, ix, issues);
    checkPreferences(data, ix, issues);
    issues.sort(ORDER);
    return new ValidationResult(issues);
  }

  // ------------------------------------------------------------------
  // 1. Coverage: does every process that is open have enough people working?
  // ------------------------------------------------------------------
  private void checkCoverage(RosterData data, CoverageContext ctx, Index ix, List<ValidationIssue> out) {
    for (LocalDate cursor = data.from(); !cursor.isAfter(data.to()); cursor = cursor.plusDays(1)) {
      final LocalDate d = cursor; // effectively final copy, used inside lambdas below
      for (BrandProcess p : data.processes()) {
        int required = calc.requiredStaff(p, d, ctx);
        if (required <= 0)
          continue; // process is closed that day

        List<Employee> primaries = ix.primaries.getOrDefault(p.getId(), List.of());

        // Who is actually working this process today?
        Set<Long> working = new LinkedHashSet<>();
        for (Employee e : primaries) {
          if (ix.isWorking(e, d))
            working.add(e.getId());
        }
        boolean hasCover = false;
        for (CoverAssignment c : ix.coversOn(d)) {
          if (Objects.equals(c.getProcess().getId(), p.getId())) {
            hasCover = true;
            if (ix.isWorking(c.getEmployee(), d))
              working.add(c.getEmployee().getId());
          }
        }
        int actual = working.size();
        if (actual >= required)
          continue;

        String brand = p.getBrand().getName();
        String proc = String.valueOf(p.getType());
        String head = String.format("%s %s, %s: needs %d, has %d.", brand, proc, fmt(d), required, actual);

        if (primaries.isEmpty() && !hasCover) {
          out.add(issue(Severity.MANDATORY, IssueType.NO_ASSIGNED_EMPLOYEE, d, p, null, required, actual,
              head + " No employee is assigned to this process.", List.of()));
          continue;
        }

        List<Employee> unavailable = primaries.stream().filter(e -> !ix.isWorking(e, d)).toList();
        String who = unavailable.stream()
            .map(e -> e.getName() + " (" + reason(e, d, ix) + ")")
            .collect(Collectors.joining(", "));
        String detail = "";
        if (!unavailable.isEmpty()) {
          detail = primaries.size() == 1 ? " Sole resource " + who + "."
              : " Unavailable: " + who + ".";
        }

        // Suggest backups: non-primary employees who are working today and not already
        // covering elsewhere.
        List<Employee> candidates = new ArrayList<>();
        for (Employee b : ix.backups.getOrDefault(p.getId(), List.of())) {
          boolean already = candidates.stream().anyMatch(x -> Objects.equals(x.getId(), b.getId()));
          Set<Long> brandsAfter = new HashSet<>(ix.brandsCoveredOn(b, d));
          brandsAfter.add(p.getBrand().getId());
          if (!already && !working.contains(b.getId()) && ix.isWorking(b, d)
              && brandsAfter.size() <= MAX_COVERS_PER_DAY) {
            candidates.add(b);
          }
        }
        String sugg = candidates.isEmpty() ? ""
            : " Possible backups: " + candidates.stream().map(e -> e.getName()).collect(Collectors.joining(", "))
                + ".";

        out.add(issue(Severity.MANDATORY, actual == 0 ? IssueType.NO_COVERAGE : IssueType.UNDERSTAFFED,
            d, p, null, required, actual, head + detail + sugg,
            candidates.stream().map(e -> e.getId()).toList()));
      }
    }
  }

  // ------------------------------------------------------------------
  // 2. Scheduled to work while on approved leave or comp-off
  // ------------------------------------------------------------------
  private void checkScheduledDuringAbsence(RosterData data, CoverageContext ctx, List<ValidationIssue> out) {
    for (RosterEntry en : data.entries()) {
      if (en.getStatus() != EntryStatus.WORK || outside(data, en.getDate()))
        continue;
      Optional<LeaveType> abs = calc.absenceOn(en.getEmployee(), en.getDate(), ctx);
      if (abs.isPresent()) {
        String what = abs.get() == LeaveType.LEAVE ? "approved leave" : "a comp-off";
        out.add(new ValidationIssue(Severity.MANDATORY, IssueType.WORKING_WHILE_ON_LEAVE, en.getDate(),
            null, null, null, en.getEmployee().getId(), en.getEmployee().getName(), 0, 0,
            en.getEmployee().getName() + " is scheduled to work on " + fmt(en.getDate())
                + " but is on " + what + ".",
            List.of()));
      }
    }
  }

  // ------------------------------------------------------------------
  // 3. Backup (cover) assignments must be realistic
  // ------------------------------------------------------------------
  private void checkCovers(RosterData data, Index ix, List<ValidationIssue> out) {
    Map<String, List<CoverAssignment>> perEmployeeDay = new LinkedHashMap<>();
    for (CoverAssignment c : data.covers()) {
      if (outside(data, c.getDate()))
        continue;
      Employee e = c.getEmployee();
      if (!ix.isWorking(e, c.getDate())) {
        BrandProcess p = c.getProcess();
        out.add(issue(Severity.MANDATORY, IssueType.COVER_NOT_WORKING, c.getDate(), p, e, 0, 0,
            e.getName() + " is assigned to cover " + p.getBrand().getName() + " " + p.getType()
                + " on " + fmt(c.getDate()) + " but is not working (" + reason(e, c.getDate(), ix) + ").",
            List.of()));
      }
      perEmployeeDay.computeIfAbsent(e.getId() + "|" + c.getDate(), k -> new ArrayList<>()).add(c);
    }
    for (List<CoverAssignment> list : perEmployeeDay.values()) {
      // Covering several processes of the SAME brand is normal (the sole resource
      // does the same).
      // Covering different brands on the same day is what we flag.
      Set<Long> brandIds = list.stream().map(c -> c.getProcess().getBrand().getId()).collect(Collectors.toSet());
      if (brandIds.size() > MAX_COVERS_PER_DAY) {
        Employee e = list.get(0).getEmployee();
        LocalDate d = list.get(0).getDate();
        String names = list.stream().map(c -> c.getProcess().getBrand().getName()).distinct()
            .collect(Collectors.joining(", "));
        out.add(new ValidationIssue(Severity.MANDATORY, IssueType.DOUBLE_COVER, d, null, null, null,
            e.getId(), e.getName(), 0, brandIds.size(),
            e.getName() + " is covering " + brandIds.size() + " brands on " + fmt(d) + " (" + names + ").",
            List.of()));
      }
    }
  }

  // ------------------------------------------------------------------
  // 4. Every full Monday-Sunday week needs at least one non-working day
  // (partial weeks at the start / end of the month are skipped)
  // ------------------------------------------------------------------
  private void checkWeeklyOffs(RosterData data, Index ix, List<ValidationIssue> out) {
    LocalDate first = data.from().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    for (Employee e : data.employees()) {
      if (!e.isActive())
        continue;
      Map<LocalDate, EntryStatus> st = ix.status.get(e.getId());
      if (st == null)
        continue;
      for (LocalDate wk = first; !wk.plusDays(6).isAfter(data.to()); wk = wk.plusDays(7)) {
        int present = 0, rest = 0;
        for (int i = 0; i < 7; i++) {
          EntryStatus s = st.get(wk.plusDays(i));
          if (s != null) {
            present++;
            if (s != EntryStatus.WORK)
              rest++;
          }
        }
        if (present == 7 && rest == 0) {
          out.add(new ValidationIssue(Severity.MANDATORY, IssueType.MISSING_WEEKLY_OFF, wk, null, null, null,
              e.getId(), e.getName(), 0, 0,
              e.getName() + " has no day off in the week " + fmt(wk) + " to " + fmt(wk.plusDays(6)) + ".",
              List.of()));
        }
      }
    }
  }

  // ------------------------------------------------------------------
  // 5. Preferences (warnings only)
  // ------------------------------------------------------------------
  private void checkPreferences(RosterData data, Index ix, List<ValidationIssue> out) {
    for (Employee e : data.employees()) {
      DayOfWeek pref = e.getPreferredWeeklyOff();
      if (!e.isActive() || pref == null)
        continue;
      Map<LocalDate, EntryStatus> st = ix.status.get(e.getId());
      if (st == null)
        continue;
      for (LocalDate d = data.from(); !d.isAfter(data.to()); d = d.plusDays(1)) {
        if (d.getDayOfWeek() == pref && st.get(d) == EntryStatus.WORK) {
          out.add(new ValidationIssue(Severity.PREFERENCE, IssueType.PREFERRED_OFF_NOT_GIVEN, d, null, null, null,
              e.getId(), e.getName(), 0, 0,
              e.getName() + " prefers " + pref.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                  + " off but is working on " + fmt(d) + ".",
              List.of()));
        }
      }
    }
  }

  // ------------------------------------------------------------------
  // helpers
  // ------------------------------------------------------------------
  private static boolean outside(RosterData data, LocalDate d) {
    return d.isBefore(data.from()) || d.isAfter(data.to());
  }

  private static ValidationIssue issue(Severity s, IssueType t, LocalDate d, BrandProcess p, Employee e,
      int required, int actual, String message, List<Long> backups) {
    return new ValidationIssue(s, t, d, p.getId(), p.getBrand().getName(), String.valueOf(p.getType()),
        e == null ? null : e.getId(), e == null ? null : e.getName(), required, actual, message, backups);
  }

  private static String fmt(LocalDate d) {
    return d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + d.getDayOfMonth() + " "
        + d.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
  }

  private static String reason(Employee e, LocalDate d, Index ix) {
    if (!e.isActive())
      return "inactive";
    EntryStatus s = ix.statusOf(e, d);
    if (s == null)
      return "not on the roster";
    return switch (s) {
      case OFF -> "weekly off";
      case LEAVE -> "on leave";
      case COMP_OFF -> "on comp-off";
      case HOLIDAY -> "public holiday";
      case WORK -> "working";
    };
  }

  /** Lookup tables built once per validation. */
  private static final class Index {
    final Map<Long, Map<LocalDate, EntryStatus>> status = new HashMap<>();
    final Map<Long, List<Employee>> primaries = new HashMap<>();
    final Map<Long, List<Employee>> backups = new HashMap<>();
    final Map<LocalDate, List<CoverAssignment>> coversByDate = new HashMap<>();

    Index(RosterData d) {
      for (RosterEntry e : d.entries()) {
        status.computeIfAbsent(e.getEmployee().getId(), k -> new HashMap<>()).put(e.getDate(), e.getStatus());
      }
      for (Assignment a : d.assignments()) {
        Map<Long, List<Employee>> m = a.isPrimary() ? primaries : backups;
        m.computeIfAbsent(a.getProcess().getId(), k -> new ArrayList<>()).add(a.getEmployee());
      }
      for (CoverAssignment c : d.covers()) {
        coversByDate.computeIfAbsent(c.getDate(), k -> new ArrayList<>()).add(c);
      }
    }

    EntryStatus statusOf(Employee e, LocalDate d) {
      Map<LocalDate, EntryStatus> m = status.get(e.getId());
      return m == null ? null : m.get(d);
    }

    boolean isWorking(Employee e, LocalDate d) {
      return e.isActive() && statusOf(e, d) == EntryStatus.WORK;
    }

    List<CoverAssignment> coversOn(LocalDate d) {
      return coversByDate.getOrDefault(d, List.of());
    }

    Set<Long> brandsCoveredOn(Employee e, LocalDate d) {
      Set<Long> brands = new HashSet<>();
      for (CoverAssignment c : coversOn(d)) {
        if (Objects.equals(c.getEmployee().getId(), e.getId()))
          brands.add(c.getProcess().getBrand().getId());
      }
      return brands;
    }
  }
}