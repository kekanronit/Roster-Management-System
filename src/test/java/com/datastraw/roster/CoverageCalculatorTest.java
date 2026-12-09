package com.datastraw.roster;

import com.datastraw.roster.entity.*;
import com.datastraw.roster.enums.CalendarType;
import com.datastraw.roster.enums.LeaveType;
import com.datastraw.roster.logic.CoverageCalculator;
import com.datastraw.roster.logic.CoverageContext;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Dates used (December 2026): Mon 14, Sun 20, Mon 21, Fri 25 = public holiday.
 */
class CoverageCalculatorTest {

  private final CoverageCalculator calc = new CoverageCalculator();

  private static final LocalDate MON_14 = LocalDate.of(2026, 12, 14);
  private static final LocalDate SUN_20 = LocalDate.of(2026, 12, 20);
  private static final LocalDate FRI_25 = LocalDate.of(2026, 12, 25); // holiday
  private static final LocalDate SAT_26 = LocalDate.of(2026, 12, 26);

  private CoverageContext ctx() {
    Holiday h = new Holiday();
    h.setDate(FRI_25);
    h.setName("Christmas Day");
    return CoverageContext.of(List.of(h), List.of(), List.of());
  }

  private BrandProcess process(long id, CalendarType type, int wk, int sun, int hol) {
    BrandProcess p = new BrandProcess();
    p.setId(id);
    p.setCalendarType(type);
    p.setMinStaffWeekday(wk);
    p.setMinStaffSunday(sun);
    p.setMinStaffHoliday(hol);
    return p;
  }

  private Employee employee(long id, boolean active) {
    Employee e = new Employee();
    e.setId(id);
    e.setName("Emp " + id);
    e.setActive(active);
    return e;
  }

  private LeaveRecord leave(Employee e, LocalDate from, LocalDate to, LeaveType type) {
    LeaveRecord l = new LeaveRecord();
    l.setEmployee(e);
    l.setStartDate(from);
    l.setEndDate(to);
    l.setType(type);
    return l;
  }

  // ---------- requiredStaff : operating calendars ----------

  @Test
  void all365_isOpenOnSundaysAndHolidays() {
    BrandProcess p = process(1, CalendarType.ALL_365, 1, 1, 1);
    assertEquals(1, calc.requiredStaff(p, MON_14, ctx()));
    assertEquals(1, calc.requiredStaff(p, SUN_20, ctx()));
    assertEquals(1, calc.requiredStaff(p, FRI_25, ctx()));
  }

  @Test
  void exceptHolidays_closedOnHolidayButOpenOnSunday() {
    BrandProcess p = process(2, CalendarType.EXCEPT_HOLIDAYS, 1, 1, 0);
    assertEquals(1, calc.requiredStaff(p, MON_14, ctx()));
    assertEquals(1, calc.requiredStaff(p, SUN_20, ctx()));
    assertEquals(0, calc.requiredStaff(p, FRI_25, ctx()));
  }

  @Test
  void exceptSunAndHolidays_closedOnBoth() {
    BrandProcess p = process(3, CalendarType.EXCEPT_SUN_HOLIDAYS, 1, 0, 0);
    assertEquals(1, calc.requiredStaff(p, MON_14, ctx()));
    assertEquals(0, calc.requiredStaff(p, SUN_20, ctx()));
    assertEquals(0, calc.requiredStaff(p, FRI_25, ctx()));
    assertEquals(1, calc.requiredStaff(p, SAT_26, ctx())); // Saturday is a normal day
  }

  @Test
  void differentMinimumsPerDayType() {
    BrandProcess p = process(4, CalendarType.ALL_365, 2, 1, 1); // like StyleHub CS
    assertEquals(2, calc.requiredStaff(p, MON_14, ctx()));
    assertEquals(1, calc.requiredStaff(p, SUN_20, ctx()));
  }

  @Test
  void holidayRuleBeatsSundayRule() {
    // A holiday that also falls on a Sunday should use the holiday minimum.
    LocalDate sundayHoliday = SUN_20;
    Holiday h = new Holiday();
    h.setDate(sundayHoliday);
    CoverageContext c = CoverageContext.of(List.of(h), List.of(), List.of());
    BrandProcess p = process(5, CalendarType.ALL_365, 1, 3, 2);
    assertEquals(2, calc.requiredStaff(p, sundayHoliday, c));
  }

  // ---------- requiredStaff : overrides ----------

  @Test
  void overrideWinsOverCalendar() {
    BrandProcess p = process(2, CalendarType.EXCEPT_HOLIDAYS, 1, 1, 0);
    CoverageOverride o = new CoverageOverride();
    o.setProcess(p);
    o.setDate(SUN_20);
    o.setMinStaff(2);
    CoverageContext c = CoverageContext.of(List.of(), List.of(o), List.of());
    assertEquals(2, calc.requiredStaff(p, SUN_20, c));
    assertEquals(1, calc.requiredStaff(p, MON_14, c)); // other days unchanged
  }

  @Test
  void overrideOnlyAppliesToItsOwnProcess() {
    BrandProcess a = process(10, CalendarType.ALL_365, 1, 1, 1);
    BrandProcess b = process(11, CalendarType.ALL_365, 1, 1, 1);
    CoverageOverride o = new CoverageOverride();
    o.setProcess(a);
    o.setDate(MON_14);
    o.setMinStaff(3);
    CoverageContext c = CoverageContext.of(List.of(), List.of(o), List.of());
    assertEquals(3, calc.requiredStaff(a, MON_14, c));
    assertEquals(1, calc.requiredStaff(b, MON_14, c));
  }

  @Test
  void isOpenReflectsRequiredStaff() {
    BrandProcess p = process(3, CalendarType.EXCEPT_SUN_HOLIDAYS, 1, 0, 0);
    assertTrue(calc.isOpen(p, MON_14, ctx()));
    assertFalse(calc.isOpen(p, SUN_20, ctx()));
  }

  // ---------- availability ----------

  @Test
  void employeeOnLeaveIsUnavailableOnlyInsideRange() {
    Employee riya = employee(1, true);
    LeaveRecord l = leave(riya, LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 16), LeaveType.LEAVE);
    CoverageContext c = CoverageContext.of(List.of(), List.of(), List.of(l));

    assertTrue(calc.isAvailable(riya, LocalDate.of(2026, 12, 13), c));
    assertFalse(calc.isAvailable(riya, LocalDate.of(2026, 12, 14), c)); // first day inclusive
    assertFalse(calc.isAvailable(riya, LocalDate.of(2026, 12, 15), c));
    assertFalse(calc.isAvailable(riya, LocalDate.of(2026, 12, 16), c)); // last day inclusive
    assertTrue(calc.isAvailable(riya, LocalDate.of(2026, 12, 17), c));
  }

  @Test
  void compOffMakesEmployeeUnavailableAndReportsType() {
    Employee isha = employee(2, true);
    LeaveRecord l = leave(isha, LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 9), LeaveType.COMP_OFF);
    CoverageContext c = CoverageContext.of(List.of(), List.of(), List.of(l));

    assertFalse(calc.isAvailable(isha, LocalDate.of(2026, 12, 9), c));
    assertEquals(Optional.of(LeaveType.COMP_OFF), calc.absenceOn(isha, LocalDate.of(2026, 12, 9), c));
  }

  @Test
  void leaveTakesPriorityOverCompOffWhenBothApply() {
    Employee e = employee(3, true);
    LocalDate d = LocalDate.of(2026, 12, 10);
    CoverageContext c = CoverageContext.of(List.of(), List.of(),
        List.of(leave(e, d, d, LeaveType.COMP_OFF), leave(e, d, d, LeaveType.LEAVE)));
    assertEquals(Optional.of(LeaveType.LEAVE), calc.absenceOn(e, d, c));
  }

  @Test
  void inactiveEmployeeIsNeverAvailable() {
    assertFalse(calc.isAvailable(employee(4, false), MON_14, ctx()));
  }

  @Test
  void leaveOfOneEmployeeDoesNotAffectAnother() {
    Employee riya = employee(1, true);
    Employee aman = employee(2, true);
    LeaveRecord l = leave(riya, MON_14, MON_14, LeaveType.LEAVE);
    CoverageContext c = CoverageContext.of(List.of(), List.of(), List.of(l));
    assertFalse(calc.isAvailable(riya, MON_14, c));
    assertTrue(calc.isAvailable(aman, MON_14, c));
  }
}