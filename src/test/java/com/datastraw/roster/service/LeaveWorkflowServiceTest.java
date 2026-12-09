package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.enums.LeaveType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class LeaveWorkflowServiceTest {

    @Autowired
    private LeaveWorkflowService leaves;

    @Autowired
    private RosterWorkflowService rosters;

    @Test
    void createListAndUpdateLeaveReturnsAffectedRosterImpact() {
        Dtos.GenerationResponse roster = rosters.generate(2200, 7);
        assertEquals(32, roster.roster().rows().size());
        LocalDate start = LocalDate.of(2200, 7, 10);
        Dtos.LeaveRequest request = new Dtos.LeaveRequest(1L, start, start.plusDays(1), LeaveType.LEAVE, "planned");

        Dtos.LeaveImpact created = leaves.create(request);

        assertNotNull(created.leaveId());
        assertEquals(1, created.impacts().size());
        assertEquals(2200, created.impacts().get(0).year());
        assertEquals(7, created.impacts().get(0).month());
        assertNotNull(created.impacts().get(0).validation());
        assertTrue(leaves.list(1L).stream().anyMatch(leave -> leave.id().equals(created.leaveId())));

        Dtos.LeaveRequest updated = new Dtos.LeaveRequest(
                1L, start, start.plusDays(2), LeaveType.COMP_OFF, "changed");
        Dtos.LeaveImpact result = leaves.update(created.leaveId(), updated);

        assertEquals(LeaveType.COMP_OFF.name(), result.type());
        assertEquals(start.plusDays(2), result.endDate());
        assertEquals(1, result.impacts().size());
        assertNotNull(result.impacts().get(0).validation());
    }
}
