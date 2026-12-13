package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.api.NotFoundException;
import com.datastraw.roster.entity.Employee;
import com.datastraw.roster.entity.LeaveRecord;
import com.datastraw.roster.entity.Roster;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.LeaveRecordRepository;
import com.datastraw.roster.repository.RosterRepository;
import com.datastraw.roster.validation.IssueType;
import com.datastraw.roster.validation.ValidationIssue;
import com.datastraw.roster.validation.ValidationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LeaveWorkflowService {

    private final LeaveRecordRepository leaves;
    private final EmployeeRepository employees;
    private final RosterRepository rosters;
    private final RosterValidationService validationService;

    @Transactional
    public Dtos.LeaveImpact create(Dtos.LeaveRequest request) {
        LeaveRecord candidate = validatedRecord(request, null);
        ensureNoOverlap(candidate);

        List<Roster> affectedRosters = affectedRosters(candidate, null);
        Map<Long, ValidationResult> before = baseline(affectedRosters);
        LeaveRecord saved = leaves.saveAndFlush(candidate);
        return impact(saved, affectedRosters, before);
    }

    @Transactional(readOnly = true)
    public List<Dtos.LeaveView> list(Long employeeId) {
        List<LeaveRecord> records = employeeId == null
                ? leaves.findAllWithEmployee()
                : leaves.findByEmployeeIdWithEmployee(employeeId);
        if (employeeId != null && !employees.existsById(employeeId)) {
            throw new NotFoundException("Employee not found: " + employeeId);
        }
        return records.stream().map(this::toView).toList();
    }

    @Transactional
    public Dtos.LeaveImpact update(Long leaveId, Dtos.LeaveRequest request) {
        LeaveRecord existing = leaves.findById(leaveId)
                .orElseThrow(() -> new NotFoundException("Leave not found: " + leaveId));
        LeaveRecord candidate = validatedRecord(request, existing);
        ensureNoOverlap(candidate);

        List<Roster> affectedRosters = affectedRosters(existing, candidate);
        Map<Long, ValidationResult> before = baseline(affectedRosters);

        existing.setEmployee(candidate.getEmployee());
        existing.setStartDate(candidate.getStartDate());
        existing.setEndDate(candidate.getEndDate());
        existing.setType(candidate.getType());
        existing.setReason(candidate.getReason());
        LeaveRecord saved = leaves.saveAndFlush(existing);
        return impact(saved, affectedRosters, before);
    }

    private LeaveRecord validatedRecord(Dtos.LeaveRequest request, LeaveRecord existing) {
        if (request == null || request.employeeId() == null || request.startDate() == null
                || request.endDate() == null || request.type() == null) {
            throw new IllegalArgumentException("employeeId, startDate, endDate, and type are required.");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw new IllegalArgumentException("endDate must be on or after startDate.");
        }

        Employee employee = employees.findById(request.employeeId())
                .orElseThrow(() -> new NotFoundException("Employee not found: " + request.employeeId()));
        if (!employee.isActive()) {
            throw new IllegalArgumentException("Leave cannot be assigned to an inactive employee.");
        }

        LeaveRecord candidate = new LeaveRecord();
        if (existing != null) {
            candidate.setId(existing.getId());
        }
        candidate.setEmployee(employee);
        candidate.setStartDate(request.startDate());
        candidate.setEndDate(request.endDate());
        candidate.setType(request.type());
        candidate.setReason(request.reason());
        return candidate;
    }

    private void ensureNoOverlap(LeaveRecord candidate) {
        Long excludeId = candidate.getId() == null ? 0L : candidate.getId();
        boolean overlaps = leaves.findOverlappingForEmployee(
                        candidate.getEmployee().getId(),
                        excludeId,
                        candidate.getStartDate(),
                        candidate.getEndDate())
                .stream()
                .anyMatch(existing -> !Objects.equals(existing.getId(), excludeId));
        if (overlaps) {
            throw new IllegalArgumentException("This employee already has leave or comp-off during those dates.");
        }
    }

    private List<Roster> affectedRosters(LeaveRecord first, LeaveRecord second) {
        Set<YearMonth> months = new TreeSet<>();
        addMonths(months, first.getStartDate(), first.getEndDate());
        if (second != null) {
            addMonths(months, second.getStartDate(), second.getEndDate());
        }
        Set<YearMonth> rosterMonths = rosters.findAll().stream()
                .map(roster -> YearMonth.of(roster.getYear(), roster.getMonth()))
                .filter(months::contains)
                .collect(Collectors.toSet());
        return rosters.findAll().stream()
                .filter(roster -> rosterMonths.contains(YearMonth.of(roster.getYear(), roster.getMonth())))
                .sorted(Comparator.comparing((Roster roster) ->
                                Objects.requireNonNull(roster).getYear())
                        .thenComparing(roster -> Objects.requireNonNull(roster).getMonth()))
                .toList();
    }

    private void addMonths(Set<YearMonth> months, LocalDate from, LocalDate to) {
        for (YearMonth month = YearMonth.from(from); !month.isAfter(YearMonth.from(to)); month = month.plusMonths(1)) {
            months.add(month);
        }
    }

    private Map<Long, ValidationResult> baseline(List<Roster> affectedRosters) {
        Map<Long, ValidationResult> results = new HashMap<>();
        for (Roster roster : affectedRosters) {
            results.put(roster.getId(), validationService.validate(roster.getId()));
        }
        return results;
    }

    private Dtos.LeaveImpact impact(
            LeaveRecord leave,
            List<Roster> affectedRosters,
            Map<Long, ValidationResult> before) {
        List<Dtos.MonthImpact> impacts = new ArrayList<>();
        for (Roster roster : affectedRosters) {
            YearMonth month = YearMonth.of(roster.getYear(), roster.getMonth());
            boolean leaveTouchesMonth = !leave.getEndDate().isBefore(month.atDay(1))
                    && !leave.getStartDate().isAfter(month.atEndOfMonth());
            ValidationResult after = leaveTouchesMonth
                    ? validationService.validateWithLeave(roster.getId(), leave)
                    : validationService.validate(roster.getId());
            ValidationResult previous = before.get(roster.getId());
            List<ValidationIssue> newGaps = leaveTouchesMonth
                    ? newlyCreatedCoverageGaps(previous, after, leave.getStartDate(), leave.getEndDate())
                    : List.of();

            String result;
            if (!newGaps.isEmpty()) {
                result = "NEW_GAPS";
            } else if (previous.mandatoryCount() > after.mandatoryCount()) {
                result = "GAPS_RESOLVED";
            } else {
                result = "NO_NEW_GAPS";
            }
            impacts.add(new Dtos.MonthImpact(roster.getYear(), roster.getMonth(), result, newGaps, after));
        }
        Employee employee = leave.getEmployee();
        return new Dtos.LeaveImpact(leave.getId(), employee.getId(), employee.getName(),
                leave.getStartDate(), leave.getEndDate(), leave.getType().name(), impacts);
    }

    private List<ValidationIssue> newlyCreatedCoverageGaps(
            ValidationResult before,
            ValidationResult after,
            LocalDate from,
            LocalDate to) {
        Map<GapKey, ValidationIssue> previous = new HashMap<>();
        before.issues().stream()
                .filter(this::isCoverageGap)
                .forEach(issue -> previous.put(gapKey(issue), issue));

        return after.issues().stream()
                .filter(this::isCoverageGap)
                .filter(issue -> issue.date() != null
                        && !issue.date().isBefore(from)
                        && !issue.date().isAfter(to))
                .filter(issue -> {
                    ValidationIssue old = previous.get(gapKey(issue));
                    return old == null || issue.actual() < old.actual() || issue.required() > old.required();
                })
                .toList();
    }

    private boolean isCoverageGap(ValidationIssue issue) {
        return issue.severity() == com.datastraw.roster.validation.Severity.MANDATORY
                && (issue.type() == IssueType.NO_COVERAGE || issue.type() == IssueType.UNDERSTAFFED);
    }

    private GapKey gapKey(ValidationIssue issue) {
        return new GapKey(issue.type(), issue.date(), issue.processId());
    }

    private Dtos.LeaveView toView(LeaveRecord leave) {
        Employee employee = leave.getEmployee();
        return new Dtos.LeaveView(leave.getId(), employee.getId(), employee.getName(),
                leave.getStartDate(), leave.getEndDate(), leave.getType().name(), leave.getReason());
    }

    private record GapKey(IssueType type, LocalDate date, Long processId) {
    }
}
