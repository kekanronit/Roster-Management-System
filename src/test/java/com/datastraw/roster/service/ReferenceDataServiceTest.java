package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ReferenceDataServiceTest {

    @Autowired
    private ReferenceDataService referenceData;

    @Test
    void returnsSeededReferenceDataWithRelationships() {
        List<Dtos.EmployeeView> employees = referenceData.employees();
        List<Dtos.BrandView> brands = referenceData.brands();
        List<Dtos.ProcessView> processes = referenceData.processes();
        List<Dtos.PodView> pods = referenceData.pods();
        List<Dtos.HolidayView> holidays = referenceData.holidays(null, null);

        assertEquals(32, employees.size());
        assertEquals(20, brands.size());
        assertEquals(30, processes.size());
        assertEquals(5, pods.size());
        assertFalse(holidays.isEmpty());
        assertTrue(employees.stream().anyMatch(employee -> !employee.assignments().isEmpty()));
        assertTrue(brands.stream().anyMatch(brand -> !brand.processes().isEmpty()));
        assertTrue(processes.stream().anyMatch(process -> !process.employees().isEmpty()));
        assertTrue(pods.stream().allMatch(pod -> pod.employeeCount() > 0));
    }

    @Test
    void filtersHolidaysByInclusiveDateRangeAndRejectsPartialRange() {
        List<Dtos.HolidayView> all = referenceData.holidays(null, null);
        assertFalse(all.isEmpty());

        LocalDate date = all.get(0).date();
        List<Dtos.HolidayView> filtered = referenceData.holidays(date, date);
        assertTrue(filtered.stream().allMatch(holiday -> holiday.date().equals(date)));
        assertThrows(IllegalArgumentException.class, () -> referenceData.holidays(date, null));
        assertThrows(IllegalArgumentException.class, () -> referenceData.holidays(date.plusDays(1), date));
    }
}
