package com.datastraw.roster.api;

import com.datastraw.roster.enums.EntryStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RosterApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void generatesReadsValidatesAndEditsRosterThroughHttp() throws Exception {
        int year = 2298;
        int month = 3;
        MvcResult generatedResult = mockMvc.perform(post("/api/rosters/{year}/{month}/generate", year, month))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roster.status").value("DRAFT"))
                .andReturn();
        JsonNode generated = objectMapper.readTree(generatedResult.getResponse().getContentAsString());
        long rosterId = generated.path("roster").path("rosterId").asLong();
        long employeeId = generated.path("roster").path("rows").get(0).path("employeeId").asLong();
        LocalDate date = LocalDate.parse(generated.path("roster").path("days").get(0).asString());

        mockMvc.perform(get("/api/rosters/{year}/{month}", year, month))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rosterId").value(rosterId))
                .andExpect(jsonPath("$.rows").isArray());

        mockMvc.perform(get("/api/rosters/{rosterId}/validation", rosterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issues").isArray());

        mockMvc.perform(put("/api/rosters/{rosterId}/entries", rosterId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new Dtos.EditEntryRequest(employeeId, date, EntryStatus.OFF))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roster.rows[0].cells").isArray());

        MvcResult persistedResult = mockMvc.perform(get("/api/rosters/{year}/{month}", year, month))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode persisted = objectMapper.readTree(persistedResult.getResponse().getContentAsString());
        JsonNode editedCell = null;
        for (JsonNode row : persisted.path("rows")) {
            if (row.path("employeeId").asLong() == employeeId) {
                int dayIndex = date.getDayOfMonth() - 1;
                editedCell = row.path("cells").get(dayIndex);
                break;
            }
        }
        assertNotNull(editedCell);
        assertEquals("OFF", editedCell.path("status").asString());
        assertTrue(editedCell.path("manual").asBoolean());
    }

    @Test
    void returnsClearClientErrorsForInvalidPeriodAndMissingRoster() throws Exception {
        mockMvc.perform(get("/api/rosters/{year}/{month}", 2298, 13))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid roster year or month."));

        mockMvc.perform(get("/api/rosters/{rosterId}/validation", 999999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Roster not found: 999999999"));
    }
}
