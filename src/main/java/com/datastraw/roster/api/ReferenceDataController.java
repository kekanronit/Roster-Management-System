package com.datastraw.roster.api;

import com.datastraw.roster.service.ReferenceDataService;
import com.datastraw.roster.service.TeamReferenceDataService;
import com.datastraw.roster.service.BrandProcessAssignmentService;
import com.datastraw.roster.service.CalendarReferenceDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReferenceDataController {

    private final ReferenceDataService referenceData;
    private final TeamReferenceDataService teamReferenceData;
    private final BrandProcessAssignmentService brandProcessAssignments;
    private final CalendarReferenceDataService calendarReferenceData;

    @GetMapping("/employees")
    public List<Dtos.EmployeeView> employees() {
        return referenceData.employees();
    }

    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.EmployeeView createEmployee(@RequestBody Dtos.EmployeeRequest request) {
        return teamReferenceData.createEmployee(request);
    }

    @PutMapping("/employees/{employeeId}")
    public Dtos.EmployeeView updateEmployee(
            @PathVariable Long employeeId,
            @RequestBody Dtos.EmployeeRequest request) {
        return teamReferenceData.updateEmployee(employeeId, request);
    }

    @DeleteMapping("/employees/{employeeId}")
    public Dtos.EmployeeView deactivateEmployee(@PathVariable Long employeeId) {
        return teamReferenceData.deactivateEmployee(employeeId);
    }

    @GetMapping("/brands")
    public List<Dtos.BrandView> brands() {
        return referenceData.brands();
    }

    @PostMapping("/brands")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.BrandView createBrand(@RequestBody Dtos.BrandRequest request) {
        return brandProcessAssignments.createBrand(request);
    }

    @PutMapping("/brands/{brandId}")
    public Dtos.BrandView updateBrand(@PathVariable Long brandId, @RequestBody Dtos.BrandRequest request) {
        return brandProcessAssignments.updateBrand(brandId, request);
    }

    @DeleteMapping("/brands/{brandId}")
    public Dtos.BrandView deactivateBrand(@PathVariable Long brandId) {
        return brandProcessAssignments.deactivateBrand(brandId);
    }

    @GetMapping("/processes")
    public List<Dtos.ProcessView> processes() {
        return referenceData.processes();
    }

    @PostMapping("/processes")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.ProcessView createProcess(@RequestBody Dtos.ProcessRequest request) {
        return brandProcessAssignments.createProcess(request);
    }

    @PutMapping("/processes/{processId}")
    public Dtos.ProcessView updateProcess(
            @PathVariable Long processId,
            @RequestBody Dtos.ProcessRequest request) {
        return brandProcessAssignments.updateProcess(processId, request);
    }

    @DeleteMapping("/processes/{processId}")
    public ResponseEntity<Void> deleteProcess(@PathVariable Long processId) {
        brandProcessAssignments.deleteProcess(processId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.AssignmentView createAssignment(@RequestBody Dtos.AssignmentRequest request) {
        return brandProcessAssignments.createAssignment(request);
    }

    @PutMapping("/assignments/{assignmentId}")
    public Dtos.AssignmentView updateAssignment(
            @PathVariable Long assignmentId,
            @RequestBody Dtos.AssignmentRequest request) {
        return brandProcessAssignments.updateAssignment(assignmentId, request);
    }

    @DeleteMapping("/assignments/{assignmentId}")
    public ResponseEntity<Void> deleteAssignment(@PathVariable Long assignmentId) {
        brandProcessAssignments.deleteAssignment(assignmentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/pods")
    public List<Dtos.PodView> pods() {
        return referenceData.pods();
    }

    @PostMapping("/pods")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.PodView createPod(@RequestBody Dtos.PodRequest request) {
        return teamReferenceData.createPod(request);
    }

    @PutMapping("/pods/{podId}")
    public Dtos.PodView updatePod(@PathVariable Long podId, @RequestBody Dtos.PodRequest request) {
        return teamReferenceData.updatePod(podId, request);
    }

    @DeleteMapping("/pods/{podId}")
    public ResponseEntity<Void> deletePod(@PathVariable Long podId) {
        teamReferenceData.deletePod(podId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/holidays")
    public List<Dtos.HolidayView> holidays(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return referenceData.holidays(from, to);
    }

    @PostMapping("/holidays")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.HolidayView createHoliday(@RequestBody Dtos.HolidayRequest request) {
        return calendarReferenceData.createHoliday(request);
    }

    @PutMapping("/holidays/{holidayId}")
    public Dtos.HolidayView updateHoliday(
            @PathVariable Long holidayId,
            @RequestBody Dtos.HolidayRequest request) {
        return calendarReferenceData.updateHoliday(holidayId, request);
    }

    @DeleteMapping("/holidays/{holidayId}")
    public ResponseEntity<Void> deleteHoliday(@PathVariable Long holidayId) {
        calendarReferenceData.deleteHoliday(holidayId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/coverage-overrides")
    public List<Dtos.CoverageOverrideView> coverageOverrides(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return referenceData.coverageOverrides(from, to);
    }

    @PostMapping("/coverage-overrides")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.CoverageOverrideView createOverride(@RequestBody Dtos.CoverageOverrideRequest request) {
        return calendarReferenceData.createOverride(request);
    }

    @PutMapping("/coverage-overrides/{overrideId}")
    public Dtos.CoverageOverrideView updateOverride(
            @PathVariable Long overrideId,
            @RequestBody Dtos.CoverageOverrideRequest request) {
        return calendarReferenceData.updateOverride(overrideId, request);
    }

    @DeleteMapping("/coverage-overrides/{overrideId}")
    public ResponseEntity<Void> deleteOverride(@PathVariable Long overrideId) {
        calendarReferenceData.deleteOverride(overrideId);
        return ResponseEntity.noContent().build();
    }
}
