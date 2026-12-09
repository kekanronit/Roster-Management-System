package com.datastraw.roster.api;

import com.datastraw.roster.service.LeaveWorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leaves")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveWorkflowService workflow;

    @PostMapping
    public Dtos.LeaveImpact create(@RequestBody Dtos.LeaveRequest request) {
        return workflow.create(request);
    }

    @GetMapping
    public List<Dtos.LeaveView> list(@RequestParam(required = false) Long employeeId) {
        return workflow.list(employeeId);
    }

    @PutMapping("/{leaveId}")
    public Dtos.LeaveImpact update(
            @PathVariable Long leaveId,
            @RequestBody Dtos.LeaveRequest request) {
        return workflow.update(leaveId, request);
    }
}
