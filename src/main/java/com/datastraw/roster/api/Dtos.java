package com.datastraw.roster.api;

import com.datastraw.roster.enums.EntryStatus;
import com.datastraw.roster.enums.LeaveType;
import com.datastraw.roster.enums.CalendarType;
import com.datastraw.roster.enums.ProcessType;
import com.datastraw.roster.generation.GenerationConflict;
import com.datastraw.roster.validation.ValidationIssue;
import com.datastraw.roster.validation.ValidationResult;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/** Request and response shapes of the REST API. */
public final class Dtos {

    private Dtos() {
    }

    // ---- roster view ----
    public record Cell(String status, boolean manual) {
    }

    public record Row(Long employeeId, String name, Long podId, String podName, String assignment, List<Cell> cells) {
    }

    public record CoverView(Long id, Long processId, String brand, String processType,
                            Long employeeId, String employeeName, LocalDate date, String note) {
    }

    public record RosterView(Long rosterId, int year, int month, String status,
                             List<LocalDate> days, List<Row> rows, List<CoverView> covers) {
    }

    // ---- edits ----
    public record EditEntryRequest(Long employeeId, LocalDate date, EntryStatus status) {
    }

    public record CoverRequest(Long processId, Long employeeId, LocalDate date) {
    }

    public record PublishResponse(String status, ValidationResult validation) {
    }

    public record GenerationResponse(RosterView roster, List<GenerationConflict> conflicts,
                                     ValidationResult validation) {
    }

    public record RosterChangeResponse(RosterView roster, ValidationResult validation) {
    }

    // ---- change handling ----
    public record LeaveRequest(Long employeeId, LocalDate startDate, LocalDate endDate, LeaveType type, String reason) {
    }

    /** newGaps = the coverage problems this leave created inside its own dates. */
    public record MonthImpact(int year, int month, String result, List<ValidationIssue> newGaps,
                              ValidationResult validation) {
    }

    public record LeaveImpact(Long leaveId, Long employeeId, String employeeName,
                              LocalDate startDate, LocalDate endDate, String type, List<MonthImpact> impacts) {
    }

    // ---- reference data ----
    public record AssignmentView(Long assignmentId, Long processId, String brand, String processType,
                                 boolean primary) {
    }

    public record EmployeeView(Long id, String name, String email, Long podId, String podName, String preferredWeeklyOff,
                               boolean active, List<AssignmentView> assignments) {
    }

    public record EmployeeRequest(String name, String email, Long podId, DayOfWeek preferredWeeklyOff,
                                  Boolean active) {
    }

    public record ProcessEmployee(Long id, String name, boolean primary) {
    }

    public record ProcessView(Long id, Long brandId, String brand, String type, String calendarType,
                              int minStaffWeekday, int minStaffSunday, int minStaffHoliday,
                              List<ProcessEmployee> employees) {
    }

    public record BrandView(Long id, String name, boolean active, boolean singleResource, List<ProcessView> processes) {
    }

    public record BrandRequest(String name, Boolean active) {
    }

    public record ProcessRequest(Long brandId, ProcessType type,
                                 CalendarType calendarType,
                                 int minStaffWeekday, int minStaffSunday, int minStaffHoliday) {
    }

    public record AssignmentRequest(Long employeeId, Long processId, boolean primary) {
    }

    public record PodView(Long id, String name, Long leadId, String leadName, int employeeCount) {
    }

    public record PodRequest(String name, Long leadId) {
    }

    public record HolidayView(Long id, LocalDate date, String name) {
    }

    public record HolidayRequest(LocalDate date, String name) {
    }

    public record CoverageOverrideView(Long id, Long processId, String brand, String processType,
                                       LocalDate date, int minStaff, String reason) {
    }

    public record CoverageOverrideRequest(Long processId, LocalDate date, int minStaff, String reason) {
    }

    public record LeaveView(Long id, Long employeeId, String employeeName, LocalDate startDate, LocalDate endDate,
                            String type, String reason) {
    }
}
