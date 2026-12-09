package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class TeamReferenceDataServiceTest {

    @Autowired
    private TeamReferenceDataService teamReferenceData;

    @Test
    void createsUpdatesAndDeactivatesEmployeeWithoutDeletingHistory() {
        Dtos.EmployeeView created = teamReferenceData.createEmployee(
                new Dtos.EmployeeRequest("Test Employee", "test.employee@example.com", null, null, null));
        assertTrue(created.active());
        assertEquals("Test Employee", created.name());

        Dtos.EmployeeView updated = teamReferenceData.updateEmployee(
                created.id(),
                new Dtos.EmployeeRequest("Updated Employee", null, null, null, true));
        assertEquals("Updated Employee", updated.name());

        Dtos.EmployeeView deactivated = teamReferenceData.deactivateEmployee(created.id());
        assertFalse(deactivated.active());
    }

    @Test
    void requiresPodMembersToBeMovedBeforePodDeletion() {
        Dtos.PodView pod = teamReferenceData.createPod(new Dtos.PodRequest("Temporary Pod", null));
        Dtos.EmployeeView employee = teamReferenceData.createEmployee(
                new Dtos.EmployeeRequest("Pod Member", null, pod.id(), null, true));

        assertThrows(IllegalStateException.class, () -> teamReferenceData.deletePod(pod.id()));

        teamReferenceData.updatePod(pod.id(), new Dtos.PodRequest("Temporary Pod", null));
        teamReferenceData.updateEmployee(
                employee.id(), new Dtos.EmployeeRequest("Pod Member", null, null, null, true));
        assertDoesNotThrow(() -> teamReferenceData.deletePod(pod.id()));
    }

    @Test
    void doesNotAllowDeactivatingCurrentPodLead() {
        assertThrows(IllegalStateException.class, () -> teamReferenceData.deactivateEmployee(3L));
    }
}
