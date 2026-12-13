package com.datastraw.roster.api;

import com.datastraw.roster.enums.LeaveType;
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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LeaveApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createsListsUpdatesAndRejectsOverlappingLeaveOverHttp() throws Exception {
        Dtos.EmployeeView employee = createEmployee();
        LocalDate start = LocalDate.of(2198, 8, 10);
        Dtos.LeaveImpact created = postLeave(new Dtos.LeaveRequest(
                employee.id(), start, start.plusDays(1), LeaveType.LEAVE, "API integration test"));

        assertNotNull(created.leaveId());
        assertTrue(created.impacts().isEmpty());

        List<Dtos.LeaveView> listed = objectMapper.readValue(
                mockMvc.perform(get("/api/leaves").param("employeeId", employee.id().toString()))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(),
                new TypeReference<List<Dtos.LeaveView>>() { });
        assertEquals(1, listed.size());
        assertEquals(created.leaveId(), listed.get(0).id());

        Dtos.LeaveRequest changedRequest = new Dtos.LeaveRequest(
                employee.id(), start.plusDays(2), start.plusDays(3), LeaveType.COMP_OFF, "Updated reason");
        Dtos.LeaveImpact updated = objectMapper.readValue(
                mockMvc.perform(put("/api/leaves/{leaveId}", created.leaveId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(changedRequest)))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(),
                Dtos.LeaveImpact.class);
        assertEquals(LeaveType.COMP_OFF.name(), updated.type());
        assertEquals(start.plusDays(3), updated.endDate());

        mockMvc.perform(post("/api/leaves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new Dtos.LeaveRequest(
                                employee.id(), start.plusDays(2), start.plusDays(2),
                                LeaveType.LEAVE, "Overlapping request"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "This employee already has leave or comp-off during those dates."));

        List<Dtos.LeaveView> persisted = objectMapper.readValue(
                mockMvc.perform(get("/api/leaves").param("employeeId", employee.id().toString()))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(),
                new TypeReference<List<Dtos.LeaveView>>() { });
        assertEquals(1, persisted.size());
        assertEquals(start.plusDays(2), persisted.get(0).startDate());
        assertEquals("COMP_OFF", persisted.get(0).type());
    }

    @Test
    void returnsStructuredNotFoundAndBadRequestResponses() throws Exception {
        mockMvc.perform(get("/api/leaves").param("employeeId", "999999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Employee not found: 999999999"));

        mockMvc.perform(put("/api/leaves/{leaveId}", 999999999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new Dtos.LeaveRequest(
                                1L, LocalDate.of(2198, 9, 1), LocalDate.of(2198, 9, 1),
                                LeaveType.LEAVE, "missing leave"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Leave not found: 999999999"));

        mockMvc.perform(post("/api/leaves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new Dtos.LeaveRequest(
                                1L, LocalDate.of(2198, 9, 2), LocalDate.of(2198, 9, 1),
                                LeaveType.LEAVE, "invalid date range"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("endDate must be on or after startDate."));
    }

    private Dtos.EmployeeView createEmployee() throws Exception {
        String name = "Leave API Employee " + UUID.randomUUID();
        MvcResult result = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new Dtos.EmployeeRequest(name, null, null, null, true))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), Dtos.EmployeeView.class);
    }

    private Dtos.LeaveImpact postLeave(Dtos.LeaveRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/leaves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), Dtos.LeaveImpact.class);
    }
}
