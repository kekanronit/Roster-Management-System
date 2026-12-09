package com.datastraw.roster.logic;

import com.datastraw.roster.entity.BrandProcess;
import com.datastraw.roster.entity.Employee;
import com.datastraw.roster.entity.LeaveRecord;
import com.datastraw.roster.enums.LeaveType;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Optional;

/**
 * The two core questions of the whole system. Pure logic, no database access,
 * so it is easy to unit test and reuse in the validator and the generator.
 *
 * 1. requiredStaff(process, date) : how many people does the PROCESS need that
 * day?
 * (the brand's operating calendar)
 * 2. isAvailable(employee, date) : can the EMPLOYEE work that day?
 * (leave, comp-off, active flag)
 *
 * Keeping these two separate is what separates "when the brand needs coverage"
 * from "when an individual is able to work".
 */
@Component
public class CoverageCalculator {

  /**
   * Minimum staff required for a process on a date.
   * Rules, in order:
   * 1. A coverage override for that exact date always wins (e.g. sale day).
   * 2. A public holiday uses the holiday rule; otherwise Sunday uses the Sunday
   * rule.
   * 3. Otherwise the weekday minimum applies (Saturday counts as a weekday).
   * A return value of 0 means the process is closed that day.
   */
  public int requiredStaff(BrandProcess process, LocalDate date, CoverageContext ctx) {
    Optional<Integer> override = ctx.overrideFor(process.getId(), date);
    if (override.isPresent()) {
      return override.get();
    }

    boolean holiday = ctx.isHoliday(date);
    boolean sunday = date.getDayOfWeek() == DayOfWeek.SUNDAY;

    return switch (process.getCalendarType()) {
      case ALL_365 -> holiday ? process.getMinStaffHoliday()
          : sunday ? process.getMinStaffSunday()
              : process.getMinStaffWeekday();
      case EXCEPT_HOLIDAYS -> holiday ? 0
          : sunday ? process.getMinStaffSunday()
              : process.getMinStaffWeekday();
      case EXCEPT_SUN_HOLIDAYS -> (holiday || sunday) ? 0
          : process.getMinStaffWeekday();
    };
  }

  /** True when the process needs at least one person on that date. */
  public boolean isOpen(BrandProcess process, LocalDate date, CoverageContext ctx) {
    return requiredStaff(process, date, ctx) > 0;
  }

  /**
   * Why the employee is absent on that date: LEAVE, COMP_OFF, or empty if not
   * absent.
   */
  public Optional<LeaveType> absenceOn(Employee employee, LocalDate date, CoverageContext ctx) {
    LeaveType found = null;
    for (LeaveRecord l : ctx.leavesOf(employee.getId())) {
      if (l.covers(date)) {
        if (l.getType() == LeaveType.LEAVE) {
          return Optional.of(LeaveType.LEAVE); // leave takes priority over comp-off
        }
        found = l.getType();
      }
    }
    return Optional.ofNullable(found);
  }

  /** An employee is available when active and not on leave or comp-off. */
  public boolean isAvailable(Employee employee, LocalDate date, CoverageContext ctx) {
    return employee.isActive() && absenceOn(employee, date, ctx).isEmpty();
  }
}