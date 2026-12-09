package com.datastraw.roster.generation;

import com.datastraw.roster.entity.CoverAssignment;
import com.datastraw.roster.entity.RosterEntry;

import java.util.List;

public record GenerationResult(
    List<RosterEntry> entries,
    List<CoverAssignment> covers,
    List<GenerationConflict> conflicts) {
}