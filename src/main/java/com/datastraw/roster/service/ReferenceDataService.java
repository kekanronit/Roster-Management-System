package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.api.NotFoundException;
import com.datastraw.roster.entity.*;
import com.datastraw.roster.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReferenceDataService {

    private final EmployeeRepository employees;
    private final BrandRepository brands;
    private final BrandProcessRepository processes;
    private final AssignmentRepository assignments;
    private final PodRepository pods;
    private final HolidayRepository holidays;
    private final CoverageOverrideRepository coverageOverrides;

    @Transactional(readOnly = true)
    public List<Dtos.EmployeeView> employees() {
        List<Assignment> allAssignments = assignments.findAllWithDetails();
        Map<Long, List<Dtos.AssignmentView>> assignmentsByEmployee = allAssignments.stream()
                .collect(Collectors.groupingBy(
                        assignment -> assignment.getEmployee().getId(),
                        Collectors.mapping(this::assignmentView, Collectors.toList())));

        return employees.findAllWithPod().stream()
                .map(employee -> employeeView(employee,
                        assignmentsByEmployee.getOrDefault(employee.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Dtos.EmployeeView employee(Long employeeId) {
        Employee employee = employees.findAllWithPod().stream()
                .filter(candidate -> candidate.getId().equals(employeeId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Employee not found: " + employeeId));
        List<Dtos.AssignmentView> employeeAssignments = assignments.findAllWithDetails().stream()
                .filter(assignment -> assignment.getEmployee().getId().equals(employeeId))
                .map(this::assignmentView)
                .toList();
        return employeeView(employee, employeeAssignments);
    }

    @Transactional(readOnly = true)
    public List<Dtos.BrandView> brands() {
        List<BrandProcess> allProcesses = processes.findAllWithBrand();
        Map<Long, List<Assignment>> assignmentsByProcess = assignments.findAllWithDetails().stream()
                .collect(Collectors.groupingBy(assignment -> assignment.getProcess().getId()));
        Map<Long, List<BrandProcess>> processesByBrand = allProcesses.stream()
                .collect(Collectors.groupingBy(process -> process.getBrand().getId()));

        return brands.findAll().stream()
                .sorted(Comparator.comparing((Brand brand) ->
                                Objects.requireNonNull(brand).getName(), String.CASE_INSENSITIVE_ORDER))
                .map(brand -> {
                    List<BrandProcess> brandProcesses = processesByBrand.getOrDefault(brand.getId(), List.of());
                    Set<Long> primaryEmployeeIds = brandProcesses.stream()
                            .flatMap(process -> assignmentsByProcess.getOrDefault(process.getId(), List.of()).stream())
                            .filter(assignment -> Objects.requireNonNull(assignment).isPrimary())
                            .map(assignment -> assignment.getEmployee().getId())
                            .collect(Collectors.toSet());
                    List<Dtos.ProcessView> processViews = brandProcesses.stream()
                            .sorted(Comparator.comparing(process -> process.getType().name()))
                            .map(process -> processView(process,
                                    assignmentsByProcess.getOrDefault(process.getId(), List.of())))
                            .toList();
                    return new Dtos.BrandView(
                            brand.getId(),
                            brand.getName(),
                            brand.isActive(),
                            primaryEmployeeIds.size() == 1,
                            processViews);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Dtos.BrandView brand(Long brandId) {
        return brands().stream()
                .filter(brand -> brand.id().equals(brandId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Brand not found: " + brandId));
    }

    @Transactional(readOnly = true)
    public List<Dtos.ProcessView> processes() {
        Map<Long, List<Assignment>> assignmentsByProcess = assignments.findAllWithDetails().stream()
                .collect(Collectors.groupingBy(assignment -> assignment.getProcess().getId()));
        return processes.findAllWithBrand().stream()
                .map(process -> processView(process,
                        assignmentsByProcess.getOrDefault(process.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Dtos.ProcessView process(Long processId) {
        return processes().stream()
                .filter(process -> process.id().equals(processId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Process not found: " + processId));
    }

    @Transactional(readOnly = true)
    public List<Dtos.PodView> pods() {
        List<Employee> allEmployees = employees.findAllWithPod();
        Map<Long, Employee> employeeById = allEmployees.stream()
                .collect(Collectors.toMap(employee -> Objects.requireNonNull(employee).getId(),
                        employee -> employee));
        Map<Long, Long> employeeCounts = allEmployees.stream()
                .filter(employee -> employee.getPod() != null)
                .collect(Collectors.groupingBy(employee -> employee.getPod().getId(), Collectors.counting()));

        return pods.findAll().stream()
                .sorted(Comparator.comparing((Pod pod) ->
                                Objects.requireNonNull(pod).getName(), String.CASE_INSENSITIVE_ORDER))
                .map(pod -> podView(pod, employeeById, employeeCounts))
                .toList();
    }

    @Transactional(readOnly = true)
    public Dtos.PodView pod(Long podId) {
        Pod pod = pods.findById(podId)
                .orElseThrow(() -> new NotFoundException("Pod not found: " + podId));
        List<Employee> allEmployees = employees.findAllWithPod();
        Map<Long, Employee> employeeById = allEmployees.stream()
                .collect(Collectors.toMap(employee -> Objects.requireNonNull(employee).getId(),
                        employee -> employee));
        Map<Long, Long> employeeCounts = allEmployees.stream()
                .filter(employee -> employee.getPod() != null)
                .collect(Collectors.groupingBy(employee -> employee.getPod().getId(), Collectors.counting()));
        return podView(pod, employeeById, employeeCounts);
    }

    @Transactional(readOnly = true)
    public List<Dtos.HolidayView> holidays(LocalDate from, LocalDate to) {
        List<Holiday> result;
        if (from == null && to == null) {
            result = holidays.findAll();
        } else if (from == null || to == null) {
            throw new IllegalArgumentException("Both from and to dates are required when filtering holidays.");
        } else {
            if (to.isBefore(from)) {
                throw new IllegalArgumentException("Holiday filter end date must be on or after start date.");
            }
            result = holidays.findByDateBetween(from, to);
        }
        return result.stream()
                .sorted(Comparator.comparing((Holiday holiday) ->
                        Objects.requireNonNull(holiday).getDate()))
                .map(holiday -> new Dtos.HolidayView(holiday.getId(), holiday.getDate(), holiday.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Dtos.HolidayView holiday(Long holidayId) {
        return holidays.findById(holidayId)
                .map(holiday -> new Dtos.HolidayView(holiday.getId(), holiday.getDate(), holiday.getName()))
                .orElseThrow(() -> new NotFoundException("Holiday not found: " + holidayId));
    }

    @Transactional(readOnly = true)
    public List<Dtos.CoverageOverrideView> coverageOverrides(LocalDate from, LocalDate to) {
        List<CoverageOverride> result;
        if (from == null && to == null) {
            result = coverageOverrides.findAllWithDetails();
        } else if (from == null || to == null) {
            throw new IllegalArgumentException("Both from and to dates are required when filtering overrides.");
        } else {
            if (to.isBefore(from)) {
                throw new IllegalArgumentException("Override filter end date must be on or after start date.");
            }
            result = coverageOverrides.findBetween(from, to);
        }
        return result.stream().map(this::coverageOverrideView).toList();
    }

    @Transactional(readOnly = true)
    public Dtos.CoverageOverrideView coverageOverride(Long overrideId) {
        CoverageOverride override = coverageOverrides.findById(overrideId)
                .orElseThrow(() -> new NotFoundException("Coverage override not found: " + overrideId));
        return coverageOverrideView(override);
    }

    private Dtos.ProcessView processView(BrandProcess process, List<Assignment> processAssignments) {
        List<Dtos.ProcessEmployee> assignedEmployees = processAssignments.stream()
                .sorted(Comparator.comparing((Assignment assignment) -> !assignment.isPrimary())
                        .thenComparing(assignment -> assignment.getEmployee().getName(),
                                String.CASE_INSENSITIVE_ORDER))
                .map(assignment -> new Dtos.ProcessEmployee(
                        assignment.getEmployee().getId(),
                        assignment.getEmployee().getName(),
                        assignment.isPrimary()))
                .toList();
        return new Dtos.ProcessView(
                process.getId(),
                process.getBrand().getId(),
                process.getBrand().getName(),
                process.getType().name(),
                process.getCalendarType().name(),
                process.getMinStaffWeekday(),
                process.getMinStaffSunday(),
                process.getMinStaffHoliday(),
                assignedEmployees);
    }

    private Dtos.EmployeeView employeeView(Employee employee, List<Dtos.AssignmentView> employeeAssignments) {
        Pod pod = employee.getPod();
        return new Dtos.EmployeeView(
                employee.getId(),
                employee.getName(),
                employee.getEmail(),
                pod == null ? null : pod.getId(),
                pod == null ? null : pod.getName(),
                employee.getPreferredWeeklyOff() == null ? null : employee.getPreferredWeeklyOff().name(),
                employee.isActive(),
                employeeAssignments);
    }

    private Dtos.PodView podView(Pod pod, Map<Long, Employee> employeeById, Map<Long, Long> employeeCounts) {
        Employee lead = pod.getLeadEmployeeId() == null ? null : employeeById.get(pod.getLeadEmployeeId());
        return new Dtos.PodView(
                pod.getId(),
                pod.getName(),
                pod.getLeadEmployeeId(),
                lead == null ? null : lead.getName(),
                Math.toIntExact(employeeCounts.getOrDefault(pod.getId(), 0L)));
    }

    private Dtos.AssignmentView assignmentView(Assignment assignment) {
        BrandProcess process = assignment.getProcess();
        return new Dtos.AssignmentView(
                assignment.getId(),
                process.getId(),
                process.getBrand().getName(),
                process.getType().name(),
                assignment.isPrimary());
    }

    private Dtos.CoverageOverrideView coverageOverrideView(CoverageOverride override) {
        BrandProcess process = override.getProcess();
        return new Dtos.CoverageOverrideView(
                override.getId(),
                process.getId(),
                process.getBrand().getName(),
                process.getType().name(),
                override.getDate(),
                override.getMinStaff(),
                override.getReason());
    }
}
