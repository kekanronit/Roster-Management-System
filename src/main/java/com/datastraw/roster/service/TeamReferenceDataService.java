package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.api.NotFoundException;
import com.datastraw.roster.entity.Employee;
import com.datastraw.roster.entity.Pod;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.PodRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TeamReferenceDataService {

    private final EmployeeRepository employees;
    private final PodRepository pods;
    private final ReferenceDataService referenceData;

    @Transactional
    public Dtos.EmployeeView createEmployee(Dtos.EmployeeRequest request) {
        Employee employee = new Employee();
        applyEmployeeRequest(employee, request, true);
        employees.saveAndFlush(employee);
        return referenceData.employee(employee.getId());
    }

    @Transactional
    public Dtos.EmployeeView updateEmployee(Long employeeId, Dtos.EmployeeRequest request) {
        Employee employee = employees.findById(employeeId)
                .orElseThrow(() -> new NotFoundException("Employee not found: " + employeeId));
        applyEmployeeRequest(employee, request, false);

        if (!employee.isActive() && pods.findByLeadEmployeeId(employeeId).size() > 0) {
            throw new IllegalStateException("Assign a new pod lead before deactivating this employee.");
        }

        employees.saveAndFlush(employee);
        return referenceData.employee(employeeId);
    }

    @Transactional
    public Dtos.EmployeeView deactivateEmployee(Long employeeId) {
        Employee employee = employees.findById(employeeId)
                .orElseThrow(() -> new NotFoundException("Employee not found: " + employeeId));
        if (!pods.findByLeadEmployeeId(employeeId).isEmpty()) {
            throw new IllegalStateException("Assign a new pod lead before deactivating this employee.");
        }
        employee.setActive(false);
        employees.saveAndFlush(employee);
        return referenceData.employee(employeeId);
    }

    @Transactional
    public Dtos.PodView createPod(Dtos.PodRequest request) {
        validatePodName(request);
        String name = request.name().trim();
        if (pods.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException("A pod with that name already exists.");
        }

        Pod pod = new Pod();
        pod.setName(name);
        pod.setLeadEmployeeId(null);
        Pod saved = pods.saveAndFlush(pod);
        assignLead(saved, request.leadId());
        saved = pods.saveAndFlush(saved);
        return referenceData.pod(saved.getId());
    }

    @Transactional
    public Dtos.PodView updatePod(Long podId, Dtos.PodRequest request) {
        validatePodName(request);
        Pod pod = pods.findById(podId)
                .orElseThrow(() -> new NotFoundException("Pod not found: " + podId));
        String name = request.name().trim();
        if (pods.existsByNameIgnoreCaseAndIdNot(name, podId)) {
            throw new IllegalArgumentException("A pod with that name already exists.");
        }
        pod.setName(name);
        assignLead(pod, request.leadId());
        pods.saveAndFlush(pod);
        return referenceData.pod(podId);
    }

    @Transactional
    public void deletePod(Long podId) {
        Pod pod = pods.findById(podId)
                .orElseThrow(() -> new NotFoundException("Pod not found: " + podId));
        boolean hasEmployees = employees.findAllWithPod().stream()
                .anyMatch(employee -> employee.getPod() != null
                        && employee.getPod().getId().equals(podId));
        if (hasEmployees) {
            throw new IllegalStateException("Move or unassign pod employees before deleting this pod.");
        }
        pods.delete(pod);
    }

    private void applyEmployeeRequest(Employee employee, Dtos.EmployeeRequest request, boolean creating) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Employee name is required.");
        }
        String name = request.name().trim();
        if (name.length() > 120) {
            throw new IllegalArgumentException("Employee name must be 120 characters or fewer.");
        }
        String email = request.email() == null || request.email().isBlank() ? null : request.email().trim();
        if (email != null && email.length() > 150) {
            throw new IllegalArgumentException("Employee email must be 150 characters or fewer.");
        }

        Pod pod = request.podId() == null
                ? null
                : pods.findById(request.podId())
                        .orElseThrow(() -> new NotFoundException("Pod not found: " + request.podId()));
        Long currentPodId = employee.getPod() == null ? null : employee.getPod().getId();
        Long requestedPodId = pod == null ? null : pod.getId();
        if (employee.getId() != null && !Objects.equals(currentPodId, requestedPodId)
                && !pods.findByLeadEmployeeId(employee.getId()).isEmpty()) {
            throw new IllegalStateException("Assign a new pod lead before moving this employee.");
        }

        employee.setName(name);
        employee.setEmail(email);
        employee.setPod(pod);
        employee.setPreferredWeeklyOff(request.preferredWeeklyOff());
        if (creating) {
            employee.setActive(request.active() == null || request.active());
        } else if (request.active() != null) {
            employee.setActive(request.active());
        }
    }

    private void assignLead(Pod pod, Long leadId) {
        if (leadId == null) {
            pod.setLeadEmployeeId(null);
            return;
        }
        Employee lead = employees.findById(leadId)
                .orElseThrow(() -> new NotFoundException("Employee not found: " + leadId));
        if (!lead.isActive()) {
            throw new IllegalArgumentException("An inactive employee cannot be a pod lead.");
        }
        if (lead.getPod() == null || (pod.getId() != null && !lead.getPod().getId().equals(pod.getId()))) {
            throw new IllegalArgumentException("Pod lead must be assigned to the same pod.");
        }
        pod.setLeadEmployeeId(leadId);
    }

    private void validatePodName(Dtos.PodRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Pod name is required.");
        }
        if (request.name().trim().length() > 100) {
            throw new IllegalArgumentException("Pod name must be 100 characters or fewer.");
        }
    }
}
