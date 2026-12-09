package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.enums.CalendarType;
import com.datastraw.roster.enums.ProcessType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class CatalogMutationServiceTest {

    @Autowired
    private BrandProcessAssignmentService catalog;

    @Autowired
    private CalendarReferenceDataService calendar;

    @Autowired
    private ReferenceDataService referenceData;

    @Test
    void managesBrandProcessAssignmentsAndGuardsReferencedProcessDeletion() {
        Dtos.BrandView brand = catalog.createBrand(new Dtos.BrandRequest("Workflow Test Brand", true));
        Dtos.ProcessView process = catalog.createProcess(new Dtos.ProcessRequest(
                brand.id(), ProcessType.CS, CalendarType.ALL_365, 1, 1, 1));
        Dtos.EmployeeView employee = referenceData.employee(1L);
        Dtos.AssignmentView assignment = catalog.createAssignment(
                new Dtos.AssignmentRequest(employee.id(), process.id(), true));

        assertEquals(brand.id(), process.brandId());
        assertTrue(assignment.primary());
        assertThrows(IllegalStateException.class, () -> catalog.deleteProcess(process.id()));

        Dtos.ProcessView updated = catalog.updateProcess(process.id(), new Dtos.ProcessRequest(
                brand.id(), ProcessType.CS, CalendarType.EXCEPT_HOLIDAYS, 2, 1, 1));
        assertEquals(CalendarType.EXCEPT_HOLIDAYS.name(), updated.calendarType());
        Dtos.AssignmentView updatedAssignment = catalog.updateAssignment(
                assignment.assignmentId(),
                new Dtos.AssignmentRequest(employee.id(), process.id(), false));
        assertFalse(updatedAssignment.primary());

        catalog.deleteAssignment(assignment.assignmentId());
        catalog.deleteProcess(process.id());
        Dtos.BrandView inactive = catalog.deactivateBrand(brand.id());
        assertFalse(inactive.active());
    }

    @Test
    void createsUpdatesListsAndDeletesHolidaysAndCoverageOverrides() {
        LocalDate holidayDate = LocalDate.of(2199, 2, 1);
        Dtos.HolidayView holiday = calendar.createHoliday(new Dtos.HolidayRequest(holidayDate, "Test Holiday"));
        assertEquals("Test Holiday", holiday.name());
        Dtos.HolidayView changedHoliday = calendar.updateHoliday(
                holiday.id(), new Dtos.HolidayRequest(holidayDate.plusDays(1), "Updated Holiday"));
        assertEquals(holidayDate.plusDays(1), changedHoliday.date());
        assertTrue(referenceData.holidays(holidayDate.plusDays(1), holidayDate.plusDays(1)).stream()
                .anyMatch(item -> item.id().equals(holiday.id())));

        Dtos.BrandView brand = catalog.createBrand(new Dtos.BrandRequest("Override Test Brand", true));
        Dtos.ProcessView process = catalog.createProcess(new Dtos.ProcessRequest(
                brand.id(), ProcessType.ACC, CalendarType.EXCEPT_SUN_HOLIDAYS, 1, 0, 0));
        LocalDate overrideDate = holidayDate.plusDays(2);
        Dtos.CoverageOverrideView override = calendar.createOverride(
                new Dtos.CoverageOverrideRequest(process.id(), overrideDate, 3, "Sale day"));
        assertEquals(3, override.minStaff());
        Dtos.CoverageOverrideView changedOverride = calendar.updateOverride(
                override.id(), new Dtos.CoverageOverrideRequest(process.id(), overrideDate, 4, "Updated sale"));
        assertEquals(4, changedOverride.minStaff());
        assertTrue(referenceData.coverageOverrides(overrideDate, overrideDate).stream()
                .anyMatch(item -> item.id().equals(override.id())));

        calendar.deleteOverride(override.id());
        calendar.deleteHoliday(holiday.id());
        catalog.deleteProcess(process.id());
    }
}
