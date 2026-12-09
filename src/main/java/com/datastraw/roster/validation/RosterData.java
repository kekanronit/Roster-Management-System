package com.datastraw.roster.validation;

import com.datastraw.roster.entity.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything the validator needs, already loaded. The validator itself never
 * touches the database.
 */
public record RosterData(
    List<Employee> employees,
    List<BrandProcess> processes,
    List<Assignment> assignments,
    List<RosterEntry> entries,
    List<CoverAssignment> covers,
    LocalDate from,
    LocalDate to) {
}