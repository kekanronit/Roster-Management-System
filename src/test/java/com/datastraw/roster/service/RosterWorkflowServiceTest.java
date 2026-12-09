package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.enums.EntryStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class RosterWorkflowServiceTest {

    @Autowired
    private RosterWorkflowService workflow;

    @Test
    void generateAndEditRosterPersistsEntriesAndReportsValidation() {
        Dtos.GenerationResponse generated = workflow.generate(2199, 2);

        assertEquals(32, generated.roster().rows().size());
        assertEquals(28, generated.roster().days().size());
        assertEquals(32 * 28, generated.roster().rows().stream()
                .mapToInt(row -> row.cells().size())
                .sum());

        Dtos.RosterChangeResponse edited = workflow.editEntry(
                generated.roster().rosterId(),
                new Dtos.EditEntryRequest(1L, generated.roster().days().get(0), EntryStatus.OFF));

        Dtos.Row employee = edited.roster().rows().stream()
                .filter(row -> row.employeeId().equals(1L))
                .findFirst()
                .orElseThrow();
        assertEquals(EntryStatus.OFF.name(), employee.cells().get(0).status());
        assertTrue(employee.cells().get(0).manual());
        assertNotNull(edited.validation());
    }
}
