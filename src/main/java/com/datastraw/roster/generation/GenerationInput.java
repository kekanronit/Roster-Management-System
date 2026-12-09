package com.datastraw.roster.generation;

import com.datastraw.roster.entity.Assignment;
import com.datastraw.roster.entity.BrandProcess;
import com.datastraw.roster.entity.Employee;
import com.datastraw.roster.entity.RosterEntry;

import java.time.LocalDate;
import java.util.List;

/**
 * lockedEntries are cells the manager edited by hand. The generator keeps them
 * exactly as they are
 * and plans everything else around them.
 */
public record GenerationInput(
    List<Employee> employees,
    List<BrandProcess> processes,
    List<Assignment> assignments,
    LocalDate from,
    LocalDate to,
    List<RosterEntry> lockedEntries) {
}