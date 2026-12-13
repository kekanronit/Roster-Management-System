package com.datastraw.roster.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReferenceDataApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createsEmployeeAndPodThenGuardsAndCompletesDeletion() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Dtos.EmployeeView employee = postJson("/api/employees",
                new Dtos.EmployeeRequest("API Employee " + suffix, null, null, null, true),
                Dtos.EmployeeView.class);
        Dtos.PodView pod = postJson("/api/pods",
                new Dtos.PodRequest("API Pod " + suffix, null),
                Dtos.PodView.class);

        Dtos.EmployeeView assigned = putJson("/api/employees/" + employee.id(),
                new Dtos.EmployeeRequest(employee.name(), null, pod.id(), DayOfWeek.MONDAY, true),
                Dtos.EmployeeView.class);
        assertEquals(pod.id(), assigned.podId());

        mockMvc.perform(delete("/api/pods/{podId}", pod.id()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").isNotEmpty());

        Dtos.EmployeeView unassigned = putJson("/api/employees/" + employee.id(),
                new Dtos.EmployeeRequest(employee.name(), null, null, DayOfWeek.MONDAY, true),
                Dtos.EmployeeView.class);
        assertNull(unassigned.podId());

        mockMvc.perform(delete("/api/pods/{podId}", pod.id()))
                .andExpect(status().isNoContent());

        MvcResult deactivatedResult = mockMvc.perform(delete("/api/employees/{employeeId}", employee.id()))
                .andExpect(status().isOk())
                .andReturn();
        Dtos.EmployeeView deactivated = objectMapper.readValue(
                deactivatedResult.getResponse().getContentAsString(), Dtos.EmployeeView.class);
        assertFalse(deactivated.active());
    }

    @Test
    void managesBrandProcessAndAssignmentThroughHttpAndEnforcesDeletionGuard() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Dtos.BrandView brand = postJson("/api/brands",
                new Dtos.BrandRequest("API Brand " + suffix, true),
                Dtos.BrandView.class);
        Dtos.EmployeeView employee = postJson("/api/employees",
                new Dtos.EmployeeRequest("API Assignee " + suffix, null, null, null, true),
                Dtos.EmployeeView.class);
        Dtos.ProcessRequest processRequest = new Dtos.ProcessRequest(
                brand.id(), com.datastraw.roster.enums.ProcessType.CS,
                com.datastraw.roster.enums.CalendarType.ALL_365, 0, 0, 0);
        Dtos.ProcessView process = postJson("/api/processes", processRequest, Dtos.ProcessView.class);

        Dtos.AssignmentView assignment = postJson("/api/assignments",
                new Dtos.AssignmentRequest(employee.id(), process.id(), true),
                Dtos.AssignmentView.class);
        assertEquals(process.id(), assignment.processId());

        Dtos.EmployeeView persisted = objectMapper.readValue(
                mockMvc.perform(get("/api/employees"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(),
                new TypeReference<List<Dtos.EmployeeView>>() { })
                .stream()
                .filter(item -> item.id().equals(employee.id()))
                .findFirst()
                .orElseThrow();
        assertEquals(assignment.assignmentId(), persisted.assignments().get(0).assignmentId());

        mockMvc.perform(delete("/api/processes/{processId}", process.id()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").isNotEmpty());

        Dtos.BrandView updatedBrand = putJson("/api/brands/" + brand.id(),
                new Dtos.BrandRequest("Updated API Brand " + suffix, true),
                Dtos.BrandView.class);
        assertEquals("Updated API Brand " + suffix, updatedBrand.name());

        mockMvc.perform(delete("/api/assignments/{assignmentId}", assignment.assignmentId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/processes/{processId}", process.id()))
                .andExpect(status().isNoContent());
        MvcResult inactiveBrandResult = mockMvc.perform(delete("/api/brands/{brandId}", brand.id()))
                .andExpect(status().isOk())
                .andReturn();
        Dtos.BrandView inactiveBrand = objectMapper.readValue(
                inactiveBrandResult.getResponse().getContentAsString(), Dtos.BrandView.class);
        assertFalse(inactiveBrand.active());
    }

    @Test
    void createsUpdatesListsAndDeletesHolidayAndCoverageOverride() throws Exception {
        String suffix = UUID.randomUUID().toString();
        LocalDate date = LocalDate.of(2198, 2, 1);
        Dtos.HolidayView holiday = postJson("/api/holidays",
                new Dtos.HolidayRequest(date, "API Holiday " + suffix),
                Dtos.HolidayView.class);

        Dtos.HolidayView updatedHoliday = putJson("/api/holidays/" + holiday.id(),
                new Dtos.HolidayRequest(date.plusDays(1), "Updated API Holiday " + suffix),
                Dtos.HolidayView.class);
        assertEquals(date.plusDays(1), updatedHoliday.date());

        List<Dtos.HolidayView> holidays = objectMapper.readValue(
                mockMvc.perform(get("/api/holidays")
                                .param("from", date.plusDays(1).toString())
                                .param("to", date.plusDays(1).toString()))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(),
                new TypeReference<List<Dtos.HolidayView>>() { });
        assertTrue(holidays.stream().anyMatch(item -> item.id().equals(holiday.id())));

        Dtos.BrandView brand = postJson("/api/brands",
                new Dtos.BrandRequest("Override Brand " + suffix, true),
                Dtos.BrandView.class);
        Dtos.ProcessView process = postJson("/api/processes",
                new Dtos.ProcessRequest(brand.id(), com.datastraw.roster.enums.ProcessType.ACC,
                        com.datastraw.roster.enums.CalendarType.ALL_365, 0, 0, 0),
                Dtos.ProcessView.class);
        Dtos.CoverageOverrideView override = postJson("/api/coverage-overrides",
                new Dtos.CoverageOverrideRequest(process.id(), date, 3, "API integration test"),
                Dtos.CoverageOverrideView.class);

        Dtos.CoverageOverrideView updatedOverride = putJson("/api/coverage-overrides/" + override.id(),
                new Dtos.CoverageOverrideRequest(process.id(), date, 4, "Updated API test"),
                Dtos.CoverageOverrideView.class);
        assertEquals(4, updatedOverride.minStaff());

        List<Dtos.CoverageOverrideView> overrides = objectMapper.readValue(
                mockMvc.perform(get("/api/coverage-overrides")
                                .param("from", date.toString())
                                .param("to", date.toString()))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(),
                new TypeReference<List<Dtos.CoverageOverrideView>>() { });
        assertTrue(overrides.stream().anyMatch(item -> item.id().equals(override.id())));

        mockMvc.perform(delete("/api/coverage-overrides/{overrideId}", override.id()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/holidays/{holidayId}", holiday.id()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/processes/{processId}", process.id()))
                .andExpect(status().isNoContent());
    }

    private <T> T postJson(String path, Object body, Class<T> responseType) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), responseType);
    }

    private <T> T putJson(String path, Object body, Class<T> responseType) throws Exception {
        MvcResult result = mockMvc.perform(put(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), responseType);
    }
}
