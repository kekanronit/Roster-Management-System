package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.api.NotFoundException;
import com.datastraw.roster.entity.*;
import com.datastraw.roster.enums.EntryStatus;
import com.datastraw.roster.enums.RosterStatus;
import com.datastraw.roster.generation.GenerationInput;
import com.datastraw.roster.generation.GenerationResult;
import com.datastraw.roster.repository.*;
import com.datastraw.roster.validation.ValidationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RosterWorkflowService {

    private final RosterRepository rosters;
    private final EmployeeRepository employees;
    private final BrandProcessRepository processes;
    private final AssignmentRepository assignments;
    private final RosterEntryRepository entries;
    private final CoverAssignmentRepository covers;
    private final CoverageContextLoader contextLoader;
    private final RosterGenerationService generator;
    private final RosterValidationService validationService;

    @Transactional
    public Dtos.GenerationResponse generate(int year, int month) {
        YearMonth period = period(year, month);
        Roster roster = rosters.findByYearAndMonth(year, month).orElseGet(Roster::new);
        if (roster.getId() != null && roster.getStatus() != RosterStatus.DRAFT) {
            throw new IllegalStateException("Only a draft roster can be regenerated.");
        }

        List<RosterEntry> lockedEntries = roster.getId() == null
                ? List.of()
                : entries.findByRosterIdWithEmployee(roster.getId()).stream()
                        .filter(entry -> Objects.requireNonNull(entry).isManualEdit())
                        .toList();

        GenerationResult generated = generator.generate(
                new GenerationInput(
                        employees.findByActiveTrue(),
                        processes.findAllWithActiveBrand(),
                        assignments.findAllWithDetails(),
                        period.atDay(1),
                        period.atEndOfMonth(),
                        lockedEntries),
                contextLoader.load(period.atDay(1), period.atEndOfMonth()));

        roster.setYear(year);
        roster.setMonth(month);
        roster.setStatus(RosterStatus.DRAFT);
        roster = rosters.saveAndFlush(roster);
        Long rosterId = roster.getId();

        if (rosterId != null) {
            covers.deleteByRosterId(rosterId);
            entries.deleteByRosterId(rosterId);
        }

        Roster managedRoster = rosters.findById(rosterId)
                .orElseThrow(() -> new IllegalStateException("Roster disappeared during generation."));
        generated.entries().forEach(entry -> entry.setRoster(managedRoster));
        generated.covers().forEach(cover -> cover.setRoster(managedRoster));
        entries.saveAll(generated.entries());
        covers.saveAll(generated.covers());
        rosters.flush();

        Dtos.RosterView view = buildView(managedRoster);
        ValidationResult validation = validationService.validate(rosterId);
        return new Dtos.GenerationResponse(view, generated.conflicts(), validation);
    }

    @Transactional(readOnly = true)
    public Dtos.RosterView getByPeriod(int year, int month) {
        period(year, month);
        Roster roster = rosters.findByYearAndMonth(year, month)
                .orElseThrow(() -> new NotFoundException("Roster not found for " + year + "-" + month + "."));
        return buildView(roster);
    }

    @Transactional(readOnly = true)
    public ValidationResult validate(Long rosterId) {
        requireRoster(rosterId);
        return validationService.validate(rosterId);
    }

    @Transactional
    public Dtos.RosterChangeResponse editEntry(Long rosterId, Dtos.EditEntryRequest request) {
        Roster roster = requireEditableRoster(rosterId);
        if (request == null || request.employeeId() == null || request.date() == null || request.status() == null) {
            throw new IllegalArgumentException("employeeId, date, and status are required.");
        }
        ensureDateInRoster(roster, request.date());

        RosterEntry entry = entries.findByRosterIdWithEmployee(rosterId).stream()
                .filter(candidate -> candidate.getEmployee().getId().equals(request.employeeId()))
                .filter(candidate -> candidate.getDate().equals(request.date()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Roster entry not found for that employee and date."));
        entry.setStatus(request.status());
        entry.setManualEdit(true);
        entries.save(entry);
        return changeResponse(rosterId);
    }

    @Transactional
    public Dtos.RosterChangeResponse addCover(Long rosterId, Dtos.CoverRequest request) {
        Roster roster = requireEditableRoster(rosterId);
        if (request == null || request.processId() == null || request.employeeId() == null || request.date() == null) {
            throw new IllegalArgumentException("processId, employeeId, and date are required.");
        }
        ensureDateInRoster(roster, request.date());

        BrandProcess process = processes.findById(request.processId())
                .orElseThrow(() -> new NotFoundException("Process not found: " + request.processId()));
        Employee employee = employees.findById(request.employeeId())
                .orElseThrow(() -> new NotFoundException("Employee not found: " + request.employeeId()));
        if (!employee.isActive()) {
            throw new IllegalArgumentException("An inactive employee cannot be assigned as cover.");
        }

        boolean assignedAsBackup = assignments.findByProcessIdWithDetails(process.getId()).stream()
                .anyMatch(assignment -> assignment.getEmployee().getId().equals(employee.getId())
                        && !assignment.isPrimary());
        if (!assignedAsBackup) {
            throw new IllegalArgumentException("Employee is not assigned as a backup for this process.");
        }

        boolean working = entries.findByRosterIdWithEmployee(rosterId).stream()
                .anyMatch(entry -> entry.getEmployee().getId().equals(employee.getId())
                        && entry.getDate().equals(request.date())
                        && entry.getStatus() == EntryStatus.WORK);
        if (!working) {
            throw new IllegalArgumentException("Cover employee must be scheduled to work on that date.");
        }

        boolean duplicate = covers.findByRosterIdWithDetails(rosterId).stream()
                .anyMatch(cover -> cover.getProcess().getId().equals(process.getId())
                        && cover.getEmployee().getId().equals(employee.getId())
                        && cover.getDate().equals(request.date()));
        if (duplicate) {
            throw new IllegalArgumentException("This employee is already covering that process on that date.");
        }

        CoverAssignment cover = new CoverAssignment();
        cover.setRoster(roster);
        cover.setProcess(process);
        cover.setEmployee(employee);
        cover.setDate(request.date());
        cover.setNote("Manually assigned backup");
        covers.saveAndFlush(cover);
        return changeResponse(rosterId);
    }

    @Transactional
    public Dtos.RosterChangeResponse removeCover(Long rosterId, Long coverId) {
        requireEditableRoster(rosterId);
        CoverAssignment cover = covers.findById(coverId)
                .orElseThrow(() -> new NotFoundException("Cover assignment not found: " + coverId));
        if (!cover.getRoster().getId().equals(rosterId)) {
            throw new NotFoundException("Cover assignment not found in roster: " + rosterId);
        }
        covers.delete(cover);
        return changeResponse(rosterId);
    }

    @Transactional
    public Dtos.PublishResponse publish(Long rosterId) {
        Roster roster = requireRoster(rosterId);
        if (roster.getStatus() == RosterStatus.PUBLISHED) {
            throw new IllegalStateException("Roster is already published.");
        }

        ValidationResult validation = validationService.validate(rosterId);
        if (!validation.canPublish()) {
            throw new IllegalStateException("Cannot publish roster: "
                    + validation.mandatoryCount() + " mandatory validation issue(s) remain.");
        }

        roster.setStatus(RosterStatus.PUBLISHED);
        rosters.saveAndFlush(roster);
        return new Dtos.PublishResponse(roster.getStatus().name(), validation);
    }

    private Dtos.RosterChangeResponse changeResponse(Long rosterId) {
        Roster roster = requireRoster(rosterId);
        return new Dtos.RosterChangeResponse(buildView(roster), validationService.validate(rosterId));
    }

    private Dtos.RosterView buildView(Roster roster) {
        List<LocalDate> days = period(roster.getYear(), roster.getMonth()).atDay(1)
                .datesUntil(period(roster.getYear(), roster.getMonth()).atEndOfMonth().plusDays(1))
                .toList();
        List<RosterEntry> rosterEntries = entries.findByRosterIdWithEmployee(roster.getId());
        Map<Long, List<RosterEntry>> entriesByEmployee = rosterEntries.stream()
                .collect(Collectors.groupingBy(entry -> entry.getEmployee().getId(), LinkedHashMap::new,
                        Collectors.toList()));
        Map<Long, Employee> employeesById = employees.findAllWithPod().stream()
                .collect(Collectors.toMap(employee -> Objects.requireNonNull(employee).getId(),
                        Function.identity()));
        Map<Long, List<Assignment>> assignmentsByEmployee = assignments.findAllWithDetails().stream()
                .collect(Collectors.groupingBy(assignment -> assignment.getEmployee().getId()));

        List<Dtos.Row> rows = new ArrayList<>();
        for (Map.Entry<Long, List<RosterEntry>> row : entriesByEmployee.entrySet()) {
            Employee employee = employeesById.get(row.getKey());
            if (employee == null) {
                throw new IllegalStateException("Employee " + row.getKey() + " for this roster no longer exists.");
            }
            Map<LocalDate, RosterEntry> entriesByDate = row.getValue().stream()
                    .collect(Collectors.toMap(entry -> Objects.requireNonNull(entry).getDate(),
                            Function.identity()));
            List<Dtos.Cell> cells = days.stream().map(date -> {
                RosterEntry entry = entriesByDate.get(date);
                if (entry == null) {
                    throw new IllegalStateException("Roster is missing an entry for employee " + employee.getId()
                            + " on " + date + ".");
                }
                return new Dtos.Cell(entry.getStatus().name(), entry.isManualEdit());
            }).toList();

            String assignmentSummary = assignmentsByEmployee.getOrDefault(employee.getId(), List.of()).stream()
                    .map(assignment -> (assignment.isPrimary() ? "" : "Backup ")
                            + assignment.getProcess().getBrand().getName() + " "
                            + assignment.getProcess().getType())
                    .collect(Collectors.joining(", "));
            Pod pod = employee.getPod();
            rows.add(new Dtos.Row(employee.getId(), employee.getName(),
                    pod == null ? null : pod.getId(),
                    pod == null ? null : pod.getName(),
                    assignmentSummary,
                    cells));
        }

        List<Dtos.CoverView> coverViews = covers.findByRosterIdWithDetails(roster.getId()).stream()
                .sorted(Comparator.comparing((CoverAssignment cover) ->
                                Objects.requireNonNull(cover).getDate())
                        .thenComparing(cover -> cover.getProcess().getId())
                        .thenComparing(cover -> cover.getEmployee().getId()))
                .map(cover -> new Dtos.CoverView(
                        cover.getId(),
                        cover.getProcess().getId(),
                        cover.getProcess().getBrand().getName(),
                        cover.getProcess().getType().name(),
                        cover.getEmployee().getId(),
                        cover.getEmployee().getName(),
                        cover.getDate(),
                        cover.getNote()))
                .toList();

        return new Dtos.RosterView(roster.getId(), roster.getYear(), roster.getMonth(), roster.getStatus().name(),
                days, rows, coverViews);
    }

    private Roster requireEditableRoster(Long rosterId) {
        Roster roster = requireRoster(rosterId);
        if (roster.getStatus() == RosterStatus.PUBLISHED) {
            throw new IllegalStateException("A published roster cannot be edited.");
        }
        return roster;
    }

    private Roster requireRoster(Long rosterId) {
        return rosters.findById(rosterId)
                .orElseThrow(() -> new NotFoundException("Roster not found: " + rosterId));
    }

    private void ensureDateInRoster(Roster roster, LocalDate date) {
        if (!YearMonth.from(date).equals(period(roster.getYear(), roster.getMonth()))) {
            throw new IllegalArgumentException("Date must be within the roster month.");
        }
    }

    private YearMonth period(int year, int month) {
        try {
            return YearMonth.of(year, month);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("Invalid roster year or month.", exception);
        }
    }
}
