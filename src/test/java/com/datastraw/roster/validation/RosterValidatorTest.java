package com.datastraw.roster.validation;

import com.datastraw.roster.entity.*;
import com.datastraw.roster.enums.*;
import com.datastraw.roster.logic.CoverageCalculator;
import com.datastraw.roster.logic.CoverageContext;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Week used in the tests: Mon 14 Dec 2026 .. Sun 20 Dec 2026 (one full
 * Monday-Sunday week).
 */
class RosterValidatorTest {

  private static final LocalDate FROM = LocalDate.of(2026, 12, 14); // Monday
  private static final LocalDate TO = LocalDate.of(2026, 12, 20); // Sunday
  private static final LocalDate TUE_15 = LocalDate.of(2026, 12, 15);
  private static final LocalDate WED_16 = LocalDate.of(2026, 12, 16);
  private static final LocalDate SAT_19 = LocalDate.of(2026, 12, 19);
  private static final LocalDate SUN_20 = LocalDate.of(2026, 12, 20);

  private final RosterValidator validator = new RosterValidator(new CoverageCalculator());

  // ---------- builders ----------
  private Brand brand(long id, String name) {
    Brand b = new Brand();
    b.setId(id);
    b.setName(name);
    return b;
  }

  private BrandProcess process(long id, Brand b, ProcessType t, CalendarType c, int wk, int sun, int hol) {
    BrandProcess p = new BrandProcess();
    p.setId(id);
    p.setBrand(b);
    p.setType(t);
    p.setCalendarType(c);
    p.setMinStaffWeekday(wk);
    p.setMinStaffSunday(sun);
    p.setMinStaffHoliday(hol);
    return p;
  }

  private Employee emp(long id, String name) {
    Employee e = new Employee();
    e.setId(id);
    e.setName(name);
    e.setActive(true);
    return e;
  }

  private Assignment assign(Employee e, BrandProcess p, boolean primary) {
    Assignment a = new Assignment();
    a.setEmployee(e);
    a.setProcess(p);
    a.setPrimary(primary);
    return a;
  }

  private CoverAssignment cover(BrandProcess p, Employee e, LocalDate d) {
    CoverAssignment c = new CoverAssignment();
    c.setProcess(p);
    c.setEmployee(e);
    c.setDate(d);
    return c;
  }

  /** One entry per day for FROM..TO, all WORK except the given overrides. */
  private List<RosterEntry> week(Employee e, Map<LocalDate, EntryStatus> overrides) {
    List<RosterEntry> list = new ArrayList<>();
    for (LocalDate d = FROM; !d.isAfter(TO); d = d.plusDays(1)) {
      RosterEntry r = new RosterEntry();
      r.setEmployee(e);
      r.setDate(d);
      r.setStatus(overrides.getOrDefault(d, EntryStatus.WORK));
      list.add(r);
    }
    return list;
  }

  private LeaveRecord leave(Employee e, LocalDate from, LocalDate to, LeaveType t) {
    LeaveRecord l = new LeaveRecord();
    l.setEmployee(e);
    l.setStartDate(from);
    l.setEndDate(to);
    l.setType(t);
    return l;
  }

  private ValidationResult run(List<Employee> emps, List<BrandProcess> procs, List<Assignment> asg,
      List<RosterEntry> entries, List<CoverAssignment> covers, CoverageContext ctx,
      LocalDate from, LocalDate to) {
    return validator.validate(new RosterData(emps, procs, asg, entries, covers, from, to), ctx);
  }

  private ValidationResult run(List<Employee> emps, List<BrandProcess> procs, List<Assignment> asg,
      List<RosterEntry> entries, List<CoverAssignment> covers, CoverageContext ctx) {
    return run(emps, procs, asg, entries, covers, ctx, FROM, TO);
  }

  private ValidationIssue first(ValidationResult r, IssueType t, LocalDate d) {
    return r.issues().stream().filter(i -> i.type() == t && d.equals(i.date())).findFirst().orElse(null);
  }

  @SafeVarargs
  private List<RosterEntry> concat(List<RosterEntry>... lists) {
    List<RosterEntry> all = new ArrayList<>();
    for (List<RosterEntry> l : lists)
      all.addAll(l);
    return all;
  }

  // ---------- scenarios ----------

  @Test
  void fullyCoveredRosterHasNoIssues() {
    Brand b = brand(1, "GlowSkin");
    BrandProcess cs = process(1, b, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee a = emp(1, "Riya Sharma");
    Employee c = emp(2, "Aman Verma");
    // each has one day off, never on the same day -> always at least one working
    List<RosterEntry> entries = concat(
        week(a, Map.of(SAT_19, EntryStatus.OFF)),
        week(c, Map.of(SUN_20, EntryStatus.OFF)));
    ValidationResult r = run(List.of(a, c), List.of(cs),
        List.of(assign(a, cs, true), assign(c, cs, true)), entries, List.of(), CoverageContext.empty());
    assertEquals(0, r.issues().size());
    assertTrue(r.canPublish());
  }

  @Test
  void soleResourceOnLeaveCreatesCoverageGapsWithExplanation() {
    Brand b = brand(1, "GlowSkin");
    BrandProcess cs = process(1, b, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma");
    Map<LocalDate, EntryStatus> o = new HashMap<>();
    o.put(TUE_15, EntryStatus.LEAVE);
    o.put(WED_16, EntryStatus.LEAVE);
    o.put(SUN_20, EntryStatus.OFF);
    ValidationResult r = run(List.of(riya), List.of(cs), List.of(assign(riya, cs, true)),
        week(riya, o), List.of(), CoverageContext.empty());

    assertEquals(3, r.count(IssueType.NO_COVERAGE));
    assertFalse(r.canPublish());
    ValidationIssue gap = first(r, IssueType.NO_COVERAGE, TUE_15);
    assertEquals(Severity.MANDATORY, gap.severity());
    assertEquals(1, gap.required());
    assertEquals(0, gap.actual());
    assertTrue(gap.message().contains("Riya Sharma"));
    assertTrue(gap.message().contains("on leave"));
    assertTrue(gap.message().contains("Sole resource"));
  }

  @Test
  void closedDayIsNotAGap() {
    Brand b = brand(1, "QuickKart");
    BrandProcess cs = process(1, b, ProcessType.CS, CalendarType.EXCEPT_SUN_HOLIDAYS, 1, 0, 0);
    Employee sana = emp(1, "Sana Khan");
    ValidationResult r = run(List.of(sana), List.of(cs), List.of(assign(sana, cs, true)),
        week(sana, Map.of(SUN_20, EntryStatus.OFF)), List.of(), CoverageContext.empty());
    assertEquals(0, r.count(IssueType.NO_COVERAGE));
    assertEquals(0, r.count(IssueType.UNDERSTAFFED));
  }

  @Test
  void understaffedWhenOverrideNeedsTwoButOnlyOneWorks() {
    Brand b = brand(2, "UrbanWear");
    BrandProcess cs = process(2, b, ProcessType.CS, CalendarType.EXCEPT_HOLIDAYS, 1, 1, 0);
    Employee aman = emp(1, "Aman Verma");
    Employee neha = emp(2, "Neha Kapoor");
    CoverageOverride o = new CoverageOverride();
    o.setProcess(cs);
    o.setDate(SUN_20);
    o.setMinStaff(2);
    CoverageContext ctx = CoverageContext.of(List.of(), List.of(o), List.of());

    List<RosterEntry> entries = concat(
        week(aman, Map.of(WED_16, EntryStatus.OFF)),
        week(neha, Map.of(SUN_20, EntryStatus.OFF)));
    ValidationResult r = run(List.of(aman, neha), List.of(cs),
        List.of(assign(aman, cs, true), assign(neha, cs, true)), entries, List.of(), ctx);

    assertEquals(1, r.count(IssueType.UNDERSTAFFED));
    ValidationIssue i = first(r, IssueType.UNDERSTAFFED, SUN_20);
    assertEquals(2, i.required());
    assertEquals(1, i.actual());
    assertTrue(i.message().contains("Neha Kapoor"));
    assertTrue(i.message().contains("weekly off"));
  }

  @Test
  void processWithNobodyAssignedIsFlaggedEveryOpenDay() {
    Brand b = brand(9, "Orphan");
    BrandProcess cs = process(9, b, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    ValidationResult r = run(List.of(), List.of(cs), List.of(), List.of(), List.of(), CoverageContext.empty());
    assertEquals(7, r.count(IssueType.NO_ASSIGNED_EMPLOYEE));
  }

  @Test
  void backupCoverResolvesTheGap() {
    Brand b = brand(1, "GlowSkin");
    BrandProcess cs = process(1, b, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma");
    Employee aman = emp(2, "Aman Verma");
    Map<LocalDate, EntryStatus> o = new HashMap<>();
    o.put(TUE_15, EntryStatus.LEAVE);
    o.put(SUN_20, EntryStatus.OFF);
    List<RosterEntry> entries = concat(week(riya, o), week(aman, Map.of(SAT_19, EntryStatus.OFF)));

    // Without cover there is a gap on Tue 15 and Sun 20 ... (Aman works both days)
    List<Assignment> asg = List.of(assign(riya, cs, true), assign(aman, cs, false));
    ValidationResult before = run(List.of(riya, aman), List.of(cs), asg, entries, List.of(), CoverageContext.empty());
    assertEquals(2, before.count(IssueType.NO_COVERAGE));

    // ... and the validator names Aman as a possible backup.
    ValidationIssue gap = first(before, IssueType.NO_COVERAGE, TUE_15);
    assertTrue(gap.backupCandidateIds().contains(2L));
    assertTrue(gap.message().contains("Possible backups: Aman Verma"));

    // Assign the cover for both days: the gaps disappear.
    List<CoverAssignment> covers = List.of(cover(cs, aman, TUE_15), cover(cs, aman, SUN_20));
    ValidationResult after = run(List.of(riya, aman), List.of(cs), asg, entries, covers, CoverageContext.empty());
    assertEquals(0, after.count(IssueType.NO_COVERAGE));
  }

  @Test
  void coverGivenToSomeoneWhoIsNotWorkingIsFlagged() {
    Brand b = brand(1, "GlowSkin");
    BrandProcess cs = process(1, b, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee aman = emp(2, "Aman Verma");
    List<RosterEntry> entries = week(aman, Map.of(TUE_15, EntryStatus.OFF));
    ValidationResult r = run(List.of(aman), List.of(cs), List.of(assign(aman, cs, false)),
        entries, List.of(cover(cs, aman, TUE_15)), CoverageContext.empty());
    assertEquals(1, r.count(IssueType.COVER_NOT_WORKING));
    assertTrue(first(r, IssueType.COVER_NOT_WORKING, TUE_15).message().contains("weekly off"));
  }

  @Test
  void oneBackupCoveringTwoBrandsOnTheSameDayIsFlagged() {
    BrandProcess p1 = process(1, brand(1, "GlowSkin"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    BrandProcess p2 = process(2, brand(2, "PetPal"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee aman = emp(2, "Aman Verma");
    ValidationResult r = run(List.of(aman), List.of(p1, p2),
        List.of(assign(aman, p1, false), assign(aman, p2, false)),
        week(aman, Map.of(SAT_19, EntryStatus.OFF)),
        List.of(cover(p1, aman, TUE_15), cover(p2, aman, TUE_15)), CoverageContext.empty());
    assertEquals(1, r.count(IssueType.DOUBLE_COVER));
  }

  @Test
  void oneBackupCoveringTwoProcessesOfTheSameBrandIsFine() {
    Brand nutri = brand(4, "NutriBox");
    BrandProcess cs = process(1, nutri, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    BrandProcess acc = process(2, nutri, ProcessType.ACC, CalendarType.EXCEPT_HOLIDAYS, 1, 1, 0);
    Employee zoya = emp(2, "Zoya Sheikh");
    ValidationResult r = run(List.of(zoya), List.of(cs, acc),
        List.of(assign(zoya, cs, false), assign(zoya, acc, false)),
        week(zoya, Map.of(SAT_19, EntryStatus.OFF)),
        List.of(cover(cs, zoya, TUE_15), cover(acc, zoya, TUE_15)), CoverageContext.empty());
    assertEquals(0, r.count(IssueType.DOUBLE_COVER));
  }

  @Test
  void workingWhileOnApprovedLeaveIsFlagged() {
    Brand b = brand(1, "GlowSkin");
    BrandProcess cs = process(1, b, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma");
    CoverageContext ctx = CoverageContext.of(List.of(), List.of(),
        List.of(leave(riya, TUE_15, TUE_15, LeaveType.LEAVE)));
    ValidationResult r = run(List.of(riya), List.of(cs), List.of(assign(riya, cs, true)),
        week(riya, Map.of(SUN_20, EntryStatus.OFF)), List.of(), ctx); // WORK on the 15th
    assertEquals(1, r.count(IssueType.WORKING_WHILE_ON_LEAVE));
    assertTrue(first(r, IssueType.WORKING_WHILE_ON_LEAVE, TUE_15).message().contains("approved leave"));
  }

  @Test
  void missingWeeklyOffIsFlaggedOnlyForFullWeeks() {
    Employee e = emp(1, "Aman Verma");
    List<RosterEntry> allWork = week(e, Map.of());
    assertEquals(1, run(List.of(e), List.of(), List.of(), allWork, List.of(), CoverageContext.empty())
        .count(IssueType.MISSING_WEEKLY_OFF));

    // a day off in the week -> fine
    List<RosterEntry> withOff = week(e, Map.of(SAT_19, EntryStatus.OFF));
    assertEquals(0, run(List.of(e), List.of(), List.of(), withOff, List.of(), CoverageContext.empty())
        .count(IssueType.MISSING_WEEKLY_OFF));

    // a partial week (Mon..Fri only) is skipped
    assertEquals(0, run(List.of(e), List.of(), List.of(), allWork, List.of(), CoverageContext.empty(),
        FROM, LocalDate.of(2026, 12, 18)).count(IssueType.MISSING_WEEKLY_OFF));
  }

  @Test
  void preferredOffNotGivenIsOnlyAPreference() {
    Employee aman = emp(1, "Aman Verma");
    aman.setPreferredWeeklyOff(DayOfWeek.MONDAY);

    ValidationResult working = run(List.of(aman), List.of(), List.of(),
        week(aman, Map.of(SAT_19, EntryStatus.OFF)), List.of(), CoverageContext.empty()); // works Monday
    assertEquals(1, working.count(IssueType.PREFERRED_OFF_NOT_GIVEN));
    assertEquals(Severity.PREFERENCE, working.issues().get(0).severity());
    assertTrue(working.canPublish()); // never blocks publishing

    ValidationResult honoured = run(List.of(aman), List.of(), List.of(),
        week(aman, Map.of(FROM, EntryStatus.OFF)), List.of(), CoverageContext.empty()); // off on Monday
    assertEquals(0, honoured.count(IssueType.PREFERRED_OFF_NOT_GIVEN));
  }

  @Test
  void mandatoryIssuesAreListedBeforePreferences() {
    Brand b = brand(1, "GlowSkin");
    BrandProcess cs = process(1, b, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma");
    riya.setPreferredWeeklyOff(DayOfWeek.MONDAY);
    ValidationResult r = run(List.of(riya), List.of(cs), List.of(assign(riya, cs, true)),
        week(riya, Map.of(TUE_15, EntryStatus.LEAVE)), List.of(), CoverageContext.empty());
    assertTrue(r.mandatoryCount() > 0);
    assertTrue(r.preferenceCount() > 0);
    assertEquals(Severity.MANDATORY, r.issues().get(0).severity());
    assertEquals(Severity.PREFERENCE, r.issues().get(r.issues().size() - 1).severity());
  }
}