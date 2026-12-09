package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.api.NotFoundException;
import com.datastraw.roster.entity.Assignment;
import com.datastraw.roster.entity.Brand;
import com.datastraw.roster.entity.BrandProcess;
import com.datastraw.roster.entity.Employee;
import com.datastraw.roster.enums.ProcessType;
import com.datastraw.roster.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class BrandProcessAssignmentService {

    private final BrandRepository brands;
    private final BrandProcessRepository processes;
    private final EmployeeRepository employees;
    private final AssignmentRepository assignments;
    private final CoverageOverrideRepository overrides;
    private final CoverAssignmentRepository covers;
    private final ReferenceDataService referenceData;

    @Transactional
    public Dtos.BrandView createBrand(Dtos.BrandRequest request) {
        validateBrandRequest(request);
        String name = requiredName(request.name(), "Brand", 120);
        if (brands.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException("A brand with that name already exists.");
        }
        Brand brand = new Brand();
        brand.setName(name);
        brand.setActive(request.active() == null || request.active());
        brands.saveAndFlush(brand);
        return referenceData.brand(brand.getId());
    }

    @Transactional
    public Dtos.BrandView updateBrand(Long brandId, Dtos.BrandRequest request) {
        validateBrandRequest(request);
        String name = requiredName(request.name(), "Brand", 120);
        Brand brand = brands.findById(brandId)
                .orElseThrow(() -> new NotFoundException("Brand not found: " + brandId));
        if (brands.existsByNameIgnoreCaseAndIdNot(name, brandId)) {
            throw new IllegalArgumentException("A brand with that name already exists.");
        }
        brand.setName(name);
        if (request.active() != null) {
            brand.setActive(request.active());
        }
        brands.saveAndFlush(brand);
        return referenceData.brand(brandId);
    }

    @Transactional
    public Dtos.BrandView deactivateBrand(Long brandId) {
        Brand brand = brands.findById(brandId)
                .orElseThrow(() -> new NotFoundException("Brand not found: " + brandId));
        brand.setActive(false);
        brands.saveAndFlush(brand);
        return referenceData.brand(brandId);
    }

    @Transactional
    public Dtos.ProcessView createProcess(Dtos.ProcessRequest request) {
        validateProcessRequest(request);
        Brand brand = activeBrand(request.brandId());
        ensureProcessTypeAvailable(brand.getId(), request.type(), null);

        BrandProcess process = new BrandProcess();
        process.setBrand(brand);
        applyProcessRequest(process, request);
        processes.saveAndFlush(process);
        return referenceData.process(process.getId());
    }

    @Transactional
    public Dtos.ProcessView updateProcess(Long processId, Dtos.ProcessRequest request) {
        validateProcessRequest(request);
        BrandProcess process = processes.findByIdWithBrand(processId)
                .orElseThrow(() -> new NotFoundException("Process not found: " + processId));
        Brand brand = activeBrand(request.brandId());
        ensureProcessTypeAvailable(brand.getId(), request.type(), processId);

        if (!Objects.equals(process.getBrand().getId(), brand.getId())
                && (assignments.existsByProcessId(processId)
                        || overrides.existsByProcessId(processId)
                        || covers.existsByProcessId(processId))) {
            throw new IllegalStateException(
                    "A process with assignments, overrides, or roster covers cannot be moved to another brand.");
        }
        process.setBrand(brand);
        applyProcessRequest(process, request);
        processes.saveAndFlush(process);
        return referenceData.process(processId);
    }

    @Transactional
    public void deleteProcess(Long processId) {
        BrandProcess process = processes.findById(processId)
                .orElseThrow(() -> new NotFoundException("Process not found: " + processId));
        if (assignments.existsByProcessId(processId)
                || overrides.existsByProcessId(processId)
                || covers.existsByProcessId(processId)) {
            throw new IllegalStateException(
                    "Remove process assignments, coverage overrides, and roster covers before deleting this process.");
        }
        processes.delete(process);
    }

    @Transactional
    public Dtos.AssignmentView createAssignment(Dtos.AssignmentRequest request) {
        validateAssignmentRequest(request);
        Employee employee = activeEmployee(request.employeeId());
        BrandProcess process = activeProcess(request.processId());
        if (assignments.existsByEmployeeIdAndProcessId(employee.getId(), process.getId())) {
            throw new IllegalArgumentException("This employee is already assigned to that process.");
        }
        Assignment assignment = new Assignment();
        assignment.setEmployee(employee);
        assignment.setProcess(process);
        assignment.setPrimary(request.primary());
        assignments.saveAndFlush(assignment);
        return assignmentView(employee.getId(), process.getId());
    }

    @Transactional
    public Dtos.AssignmentView updateAssignment(Long assignmentId, Dtos.AssignmentRequest request) {
        validateAssignmentRequest(request);
        Assignment assignment = assignments.findById(assignmentId)
                .orElseThrow(() -> new NotFoundException("Assignment not found: " + assignmentId));
        Employee employee = activeEmployee(request.employeeId());
        BrandProcess process = activeProcess(request.processId());

        boolean changedPair = !Objects.equals(assignment.getEmployee().getId(), employee.getId())
                || !Objects.equals(assignment.getProcess().getId(), process.getId());
        if (changedPair && assignments.existsByEmployeeIdAndProcessId(employee.getId(), process.getId())) {
            throw new IllegalArgumentException("This employee is already assigned to that process.");
        }
        assignment.setEmployee(employee);
        assignment.setProcess(process);
        assignment.setPrimary(request.primary());
        assignments.saveAndFlush(assignment);
        return assignmentView(employee.getId(), process.getId());
    }

    @Transactional
    public void deleteAssignment(Long assignmentId) {
        Assignment assignment = assignments.findById(assignmentId)
                .orElseThrow(() -> new NotFoundException("Assignment not found: " + assignmentId));
        if (covers.existsByProcessIdAndEmployeeId(
                assignment.getProcess().getId(), assignment.getEmployee().getId())) {
            throw new IllegalStateException(
                    "This assignment is used by roster covers. Remove those covers before deleting it.");
        }
        assignments.delete(assignment);
    }

    private Dtos.AssignmentView assignmentView(Long employeeId, Long processId) {
        return referenceData.employee(employeeId).assignments().stream()
                .filter(assignment -> assignment.processId().equals(processId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Saved assignment could not be reloaded."));
    }

    private Brand activeBrand(Long brandId) {
        Brand brand = brands.findById(brandId)
                .orElseThrow(() -> new NotFoundException("Brand not found: " + brandId));
        if (!brand.isActive()) {
            throw new IllegalArgumentException("An inactive brand cannot receive new or updated processes.");
        }
        return brand;
    }

    private BrandProcess activeProcess(Long processId) {
        BrandProcess process = processes.findByIdWithBrand(processId)
                .orElseThrow(() -> new NotFoundException("Process not found: " + processId));
        if (!process.getBrand().isActive()) {
            throw new IllegalArgumentException("An assignment cannot be added to an inactive brand.");
        }
        return process;
    }

    private Employee activeEmployee(Long employeeId) {
        Employee employee = employees.findById(employeeId)
                .orElseThrow(() -> new NotFoundException("Employee not found: " + employeeId));
        if (!employee.isActive()) {
            throw new IllegalArgumentException("An inactive employee cannot be assigned.");
        }
        return employee;
    }

    private void applyProcessRequest(BrandProcess process, Dtos.ProcessRequest request) {
        process.setType(request.type());
        process.setCalendarType(request.calendarType());
        process.setMinStaffWeekday(request.minStaffWeekday());
        process.setMinStaffSunday(request.minStaffSunday());
        process.setMinStaffHoliday(request.minStaffHoliday());
    }

    private void validateProcessRequest(Dtos.ProcessRequest request) {
        if (request == null || request.brandId() == null || request.type() == null
                || request.calendarType() == null) {
            throw new IllegalArgumentException("brandId, type, and calendarType are required.");
        }
        if (request.minStaffWeekday() < 0 || request.minStaffSunday() < 0 || request.minStaffHoliday() < 0) {
            throw new IllegalArgumentException("Minimum staffing values cannot be negative.");
        }
    }

    private void validateBrandRequest(Dtos.BrandRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Brand request body is required.");
        }
    }

    private void ensureProcessTypeAvailable(Long brandId, ProcessType type, Long excludingProcessId) {
        boolean duplicate = excludingProcessId == null
                ? processes.existsByBrand_IdAndType(brandId, type)
                : processes.existsByBrand_IdAndTypeAndIdNot(brandId, type, excludingProcessId);
        if (duplicate) {
            throw new IllegalArgumentException("That brand already has a process of this type.");
        }
    }

    private void validateAssignmentRequest(Dtos.AssignmentRequest request) {
        if (request == null || request.employeeId() == null || request.processId() == null) {
            throw new IllegalArgumentException("employeeId and processId are required.");
        }
    }

    private String requiredName(String value, String kind, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(kind + " name is required.");
        }
        String name = value.trim();
        if (name.length() > maxLength) {
            throw new IllegalArgumentException(kind + " name must be " + maxLength + " characters or fewer.");
        }
        return name;
    }
}
