package com.datastraw.roster.generation;

import com.datastraw.roster.entity.*;
import com.datastraw.roster.enums.*;
import com.datastraw.roster.logic.CoverageCalculator;
import com.datastraw.roster.logic.CoverageContext;
import com.datastraw.roster.validation.*;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Week used: Mon 14 Dec 2026 .. Sun 20 Dec 2026 (a second week runs to Sun 27
 * Dec; Fri 25 Dec is a holiday).
 */
class RosterGeneratorTest {

  private static final LocalDate MON_14 = LocalDate.of(2026, 12, 14);
  private static final LocalDate TUE_15 = LocalDate.of(2026, 12, 15);
  private static final LocalDate WED_16 = LocalDate.of(2026, 12, 16);
  private static final LocalDate SUN_20 = LocalDate.of(2026, 12, 20);
  private static final LocalDate FRI_25 = LocalDate.of(2026, 12, 25);
  private static final LocalDate SUN_27 = LocalDate.of(2026, 12, 27);

  private final CoverageCalculator calc = new CoverageCalculator();
  private final RosterGenerator generator = new RosterGenerator(calc);
  private final RosterValidator validator = new RosterValidator(calc);

  // ---------- builders ----------
  private Brand brand(long id, String name) {
    Brand b = new Brand();
    b.setId(id);
    b.setName(name);
    return b;
  }

  private BrandProcess proc(long id, Brand b, ProcessType t, CalendarType c, int wk, int sun, int hol) {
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

  private Employee emp(long id, String name, DayOfWeek pref) {
    Employee e = new Employee();
    e.setId(id);
    e.setName(name);
    e.setActive(true);
    e.setPreferredWeeklyOff(pref);
    return e;
  }

  private Assignment asg(Employee e, BrandProcess p, boolean primary) {
    Assignment a = new Assignment();
    a.setEmployee(e);
    a.setProcess(p);
    a.setPrimary(primary);
    return a;
  }

  private LeaveRecord leave(Employee e, LocalDate from, LocalDate to, LeaveType t) {
    LeaveRecord l = new LeaveRecord();
    l.setEmployee(e);
    l.setStartDate(from);
    l.setEndDate(to);
    l.setType(t);
    return l;
  }

  private RosterEntry locked(Employee e, LocalDate d, EntryStatus s) {
    RosterEntry r = new RosterEntry();
    r.setEmployee(e);
    r.setDate(d);
    r.setStatus(s);
    r.setManualEdit(true);
    return r;
  }

  private record Outcome(GenerationResult gen, ValidationResult val) {
  }

  private Outcome run(List<Employee> emps, List<BrandProcess> procs, List<Assignment> asgs,
      List<RosterEntry> lockedEntries, CoverageContext ctx, LocalDate from, LocalDate to) {
    GenerationResult g = generator.generate(new GenerationInput(emps, procs, asgs, from, to, lockedEntries), ctx);
    ValidationResult v = validator.validate(new RosterData(emps, procs, asgs, g.entries(), g.covers(), from, to), ctx);
    return new Outcome(g, v);
  }

  private Outcome runWeek(List<Employee> emps, List<BrandProcess> procs, List<Assignment> asgs) {
    return run(emps, procs, asgs, List.of(), CoverageContext.empty(), MON_14, SUN_20);
  }

  private EntryStatus status(Outcome o, Employee e, LocalDate d) {
    return o.gen().entries().stream()
        .filter(x -> x.getEmployee().getId().equals(e.getId()) && x.getDate().equals(d))
        .findFirst().orElseThrow().getStatus();
  }

  private long count(Outcome o, Employee e, EntryStatus s) {
    return o.gen().entries().stream().filter(x -> x.getEmployee().getId().equals(e.getId()) && x.getStatus() == s)
        .count();
  }

  // ---------- scenarios ----------

  @Test
  void soleResourceGetsHerPreferredOffCoveredByTheFloater() {
    BrandProcess cs = proc(1, brand(1, "GlowSkin"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma", DayOfWeek.MONDAY);
    Employee rajat = emp(2, "Rajat Kulkarni", null); // floater: backup only
    Outcome o = runWeek(List.of(riya, rajat), List.of(cs), List.of(asg(riya, cs, true), asg(rajat, cs, false)));

    assertEquals(EntryStatus.OFF, status(o, riya, MON_14)); // preference honoured
    assertEquals(1, count(o, riya, EntryStatus.OFF));
    assertEquals(1, o.gen().covers().size());
    assertEquals(MON_14, o.gen().covers().get(0).getDate());
    assertEquals(2L, o.gen().covers().get(0).getEmployee().getId().longValue());
    assertEquals(EntryStatus.WORK, status(o, rajat, MON_14)); // the floater works the day he covers
    assertEquals(1, count(o, rajat, EntryStatus.OFF)); // floater also gets a weekly off
    assertEquals(0, o.val().mandatoryCount());
    assertEquals(0, o.gen().conflicts().size());
  }

  @Test
  void soleResourceWithoutBackupIsReportedNotHidden() {
    BrandProcess cs = proc(1, brand(1, "GlowSkin"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma", null);
    Outcome o = runWeek(List.of(riya), List.of(cs), List.of(asg(riya, cs, true)));

    assertEquals(0, count(o, riya, EntryStatus.OFF)); // coverage is never broken silently
    assertEquals(1, o.gen().conflicts().size());
    String msg = o.gen().conflicts().get(0).message();
    assertTrue(msg.contains("No safe weekly off for Riya Sharma"));
    assertTrue(msg.contains("no backup"));
    assertEquals(1, o.val().count(IssueType.MISSING_WEEKLY_OFF));
    assertEquals(0, o.val().count(IssueType.NO_COVERAGE));
  }

  @Test
  void preferenceIsHonouredWhenCoverageAllowsIt() {
    BrandProcess cs = proc(1, brand(1, "UrbanWear"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee aman = emp(1, "Aman Verma", DayOfWeek.TUESDAY);
    Employee neha = emp(2, "Neha Kapoor", DayOfWeek.THURSDAY);
    Outcome o = runWeek(List.of(aman, neha), List.of(cs), List.of(asg(aman, cs, true), asg(neha, cs, true)));
    assertEquals(EntryStatus.OFF, status(o, aman, TUE_15));
    assertEquals(EntryStatus.OFF, status(o, neha, LocalDate.of(2026, 12, 17)));
    assertEquals(0, o.val().mandatoryCount());
    assertEquals(0, o.val().preferenceCount());
  }

  @Test
  void coverageBeatsPreferenceWhenTwoPeopleWantTheSameDay() {
    BrandProcess cs = proc(1, brand(1, "UrbanWear"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee a = emp(1, "Aman Verma", DayOfWeek.MONDAY);
    Employee b = emp(2, "Neha Kapoor", DayOfWeek.MONDAY);
    Outcome o = runWeek(List.of(a, b), List.of(cs), List.of(asg(a, cs, true), asg(b, cs, true)));
    assertEquals(0, o.val().mandatoryCount()); // someone always covers Monday
    assertEquals(1, o.val().preferenceCount()); // one person misses their preference
    assertTrue(o.val().canPublish());
  }

  @Test
  void closedSundayCountsAsTheWeeklyOff() {
    BrandProcess cs = proc(1, brand(3, "QuickKart"), ProcessType.CS, CalendarType.EXCEPT_SUN_HOLIDAYS, 1, 0, 0);
    Employee sana = emp(1, "Sana Khan", DayOfWeek.SUNDAY);
    Outcome o = runWeek(List.of(sana), List.of(cs), List.of(asg(sana, cs, true)));
    assertEquals(EntryStatus.OFF, status(o, sana, SUN_20));
    assertEquals(1, count(o, sana, EntryStatus.OFF)); // no extra weekly off is invented
    assertEquals(0, o.gen().covers().size());
    assertEquals(0, o.val().issues().size());
  }

  @Test
  void publicHolidayRulesDependOnTheOperatingCalendar() {
    Holiday h = new Holiday();
    h.setDate(FRI_25);
    h.setName("Christmas");
    CoverageContext ctx = CoverageContext.of(List.of(h), List.of(), List.of());
    BrandProcess open365 = proc(1, brand(1, "GlowSkin"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    BrandProcess closed = proc(2, brand(2, "Zenith Tea"), ProcessType.CS, CalendarType.EXCEPT_HOLIDAYS, 1, 1, 0);
    Employee riya = emp(1, "Riya Sharma", DayOfWeek.MONDAY);
    Employee rajat = emp(2, "Rajat Kulkarni", null);
    Employee ananya = emp(3, "Ananya Reddy", DayOfWeek.WEDNESDAY);
    Outcome o = run(List.of(riya, rajat, ananya), List.of(open365, closed),
        List.of(asg(riya, open365, true), asg(rajat, open365, false), asg(rajat, closed, false),
            asg(ananya, closed, true)),
        List.of(), ctx, MON_14, SUN_27);

    assertEquals(EntryStatus.WORK, status(o, riya, FRI_25)); // 365-day brand works the holiday
    assertEquals(EntryStatus.HOLIDAY, status(o, ananya, FRI_25)); // closed brand gets the holiday off
    assertEquals(0, o.val().mandatoryCount());
  }

  @Test
  void leaveGapIsFilledByABackup() {
    BrandProcess cs = proc(1, brand(1, "GlowSkin"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma", DayOfWeek.MONDAY);
    Employee rajat = emp(2, "Rajat Kulkarni", null);
    CoverageContext ctx = CoverageContext.of(List.of(), List.of(),
        List.of(leave(riya, TUE_15, WED_16, LeaveType.LEAVE)));
    Outcome o = run(List.of(riya, rajat), List.of(cs), List.of(asg(riya, cs, true), asg(rajat, cs, false)),
        List.of(), ctx, MON_14, SUN_20);

    assertEquals(EntryStatus.LEAVE, status(o, riya, TUE_15));
    assertEquals(EntryStatus.LEAVE, status(o, riya, WED_16));
    assertEquals(2, o.gen().covers().size()); // Rajat covers both leave days
    assertEquals(0, o.val().mandatoryCount());
  }

  @Test
  void leaveWithoutAnyBackupIsReportedWithTheDate() {
    BrandProcess cs = proc(1, brand(1, "GlowSkin"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma", null);
    CoverageContext ctx = CoverageContext.of(List.of(), List.of(),
        List.of(leave(riya, TUE_15, WED_16, LeaveType.LEAVE)));
    Outcome o = run(List.of(riya), List.of(cs), List.of(asg(riya, cs, true)), List.of(), ctx, MON_14, SUN_20);
    assertEquals(2, o.val().count(IssueType.NO_COVERAGE));
    assertTrue(o.gen().conflicts().stream()
        .anyMatch(c -> c.message().contains("Tue 15 Dec") && c.message().contains("No backup")));
    assertFalse(o.val().canPublish());
  }

  @Test
  void manualEditsAreKeptAndPlannedAround() {
    BrandProcess cs = proc(1, brand(1, "UrbanWear"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee a = emp(1, "Aman Verma", DayOfWeek.MONDAY);
    Employee b = emp(2, "Neha Kapoor", null);
    // The manager forced Aman to WORK on Monday and gave Neha a Wednesday off.
    List<RosterEntry> lockedEntries = List.of(locked(a, MON_14, EntryStatus.WORK), locked(b, WED_16, EntryStatus.OFF));
    Outcome o = run(List.of(a, b), List.of(cs), List.of(asg(a, cs, true), asg(b, cs, true)),
        lockedEntries, CoverageContext.empty(), MON_14, SUN_20);

    assertEquals(EntryStatus.WORK, status(o, a, MON_14));
    assertEquals(EntryStatus.OFF, status(o, b, WED_16));
    assertTrue(o.gen().entries().stream().filter(x -> x.getEmployee().getId() == 1L && x.getDate().equals(MON_14))
        .findFirst().orElseThrow().isManualEdit());
    assertEquals(1, count(o, b, EntryStatus.OFF)); // Neha's locked off counts as her weekly off
    assertEquals(1, count(o, a, EntryStatus.OFF)); // Aman's off moved away from Monday
    assertEquals(0, o.val().mandatoryCount());
  }

  @Test
  void oneBackupNeverCoversTwoBrandsOnTheSameDay() {
    BrandProcess p1 = proc(1, brand(1, "GlowSkin"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    BrandProcess p2 = proc(2, brand(2, "PetPal"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma", DayOfWeek.MONDAY);
    Employee priya = emp(2, "Priya Nair", DayOfWeek.MONDAY); // both want the same day
    Employee zoya = emp(3, "Zoya Sheikh", null); // one shared backup
    Outcome o = runWeek(List.of(riya, priya, zoya), List.of(p1, p2),
        List.of(asg(riya, p1, true), asg(priya, p2, true), asg(zoya, p1, false), asg(zoya, p2, false)));
    assertEquals(0, o.val().count(IssueType.DOUBLE_COVER));
    assertEquals(0, o.val().mandatoryCount());
    assertEquals(1, o.val().preferenceCount()); // one of them did not get Monday
  }

  @Test
  void oneBackupCanCoverTwoProcessesOfTheSameBrand() {
    Brand nutri = brand(4, "NutriBox");
    BrandProcess cs = proc(1, nutri, ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    BrandProcess acc = proc(2, nutri, ProcessType.ACC, CalendarType.EXCEPT_HOLIDAYS, 1, 1, 0);
    Employee rohit = emp(1, "Rohit Patil", DayOfWeek.WEDNESDAY); // sole resource of both processes
    Employee zoya = emp(2, "Zoya Sheikh", null);
    Outcome o = runWeek(List.of(rohit, zoya), List.of(cs, acc),
        List.of(asg(rohit, cs, true), asg(rohit, acc, true), asg(zoya, cs, false), asg(zoya, acc, false)));
    assertEquals(EntryStatus.OFF, status(o, rohit, LocalDate.of(2026, 12, 16)));
    assertEquals(2, o.gen().covers().size()); // both processes covered by Zoya that day
    assertEquals(0, o.val().mandatoryCount());
  }

  @Test
  void sharedProcessNeedingTwoOfThreeStillGivesEveryoneAnOff() {
    BrandProcess cs = proc(1, brand(10, "StyleHub"), ProcessType.CS, CalendarType.ALL_365, 2, 1, 1);
    Employee rahul = emp(1, "Rahul Bhatt", DayOfWeek.SUNDAY);
    Employee kavya = emp(2, "Kavya Rao", DayOfWeek.TUESDAY);
    Employee sameer = emp(3, "Sameer Qureshi", DayOfWeek.SATURDAY);
    Outcome o = runWeek(List.of(rahul, kavya, sameer), List.of(cs),
        List.of(asg(rahul, cs, true), asg(kavya, cs, true), asg(sameer, cs, true)));
    assertEquals(1, count(o, rahul, EntryStatus.OFF));
    assertEquals(1, count(o, kavya, EntryStatus.OFF));
    assertEquals(1, count(o, sameer, EntryStatus.OFF));
    assertEquals(0, o.val().mandatoryCount());
    assertEquals(0, o.val().preferenceCount());
  }

  @Test
  void overrideDayKeepsEveryoneWorking() {
    BrandProcess cs = proc(1, brand(10, "StyleHub"), ProcessType.CS, CalendarType.ALL_365, 2, 1, 1);
    Employee rahul = emp(1, "Rahul Bhatt", DayOfWeek.WEDNESDAY); // Wed 16 is the sale day
    Employee kavya = emp(2, "Kavya Rao", DayOfWeek.WEDNESDAY);
    Employee sameer = emp(3, "Sameer Qureshi", DayOfWeek.WEDNESDAY);
    CoverageOverride ov = new CoverageOverride();
    ov.setProcess(cs);
    ov.setDate(WED_16);
    ov.setMinStaff(3);
    CoverageContext ctx = CoverageContext.of(List.of(), List.of(ov), List.of());
    Outcome o = run(List.of(rahul, kavya, sameer), List.of(cs),
        List.of(asg(rahul, cs, true), asg(kavya, cs, true), asg(sameer, cs, true)), List.of(), ctx, MON_14, SUN_20);
    for (Employee e : List.of(rahul, kavya, sameer))
      assertEquals(EntryStatus.WORK, status(o, e, WED_16));
    assertEquals(0, o.val().mandatoryCount());
  }

  @Test
  void resultIsTheSameEveryTime() {
    BrandProcess cs = proc(1, brand(1, "GlowSkin"), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1);
    Employee riya = emp(1, "Riya Sharma", DayOfWeek.MONDAY);
    Employee rajat = emp(2, "Rajat Kulkarni", null);
    List<Assignment> a = List.of(asg(riya, cs, true), asg(rajat, cs, false));
    Outcome one = runWeek(List.of(riya, rajat), List.of(cs), a);
    Outcome two = runWeek(List.of(riya, rajat), List.of(cs), a);
    for (int i = 0; i < one.gen().entries().size(); i++) {
      assertEquals(one.gen().entries().get(i).getStatus(), two.gen().entries().get(i).getStatus());
    }
  }
}