package com.datastraw.roster.api;

import com.datastraw.roster.service.RosterWorkflowService;
import com.datastraw.roster.validation.ValidationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rosters")
@RequiredArgsConstructor
public class RosterController {

    private final RosterWorkflowService workflow;

    @PostMapping("/{year}/{month}/generate")
    public Dtos.GenerationResponse generate(@PathVariable int year, @PathVariable int month) {
        return workflow.generate(year, month);
    }

    @GetMapping("/{year}/{month}")
    public Dtos.RosterView getByPeriod(@PathVariable int year, @PathVariable int month) {
        return workflow.getByPeriod(year, month);
    }

    @GetMapping("/{rosterId}/validation")
    public ValidationResult validate(@PathVariable Long rosterId) {
        return workflow.validate(rosterId);
    }

    @PutMapping("/{rosterId}/entries")
    public Dtos.RosterChangeResponse editEntry(
            @PathVariable Long rosterId,
            @RequestBody Dtos.EditEntryRequest request) {
        return workflow.editEntry(rosterId, request);
    }

    @PostMapping("/{rosterId}/covers")
    public Dtos.RosterChangeResponse addCover(
            @PathVariable Long rosterId,
            @RequestBody Dtos.CoverRequest request) {
        return workflow.addCover(rosterId, request);
    }

    @DeleteMapping("/{rosterId}/covers/{coverId}")
    public Dtos.RosterChangeResponse removeCover(@PathVariable Long rosterId, @PathVariable Long coverId) {
        return workflow.removeCover(rosterId, coverId);
    }

    @PostMapping("/{rosterId}/publish")
    public Dtos.PublishResponse publish(@PathVariable Long rosterId) {
        return workflow.publish(rosterId);
    }
}
