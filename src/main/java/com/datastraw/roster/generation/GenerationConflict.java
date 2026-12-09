package com.datastraw.roster.generation;

import java.time.LocalDate;

/**
 * Something the generator could not solve by itself, with the reason. The
 * manager must decide.
 */
public record GenerationConflict(LocalDate date, Long processId, Long employeeId, String message) {
}