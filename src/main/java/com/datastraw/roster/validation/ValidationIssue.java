package com.datastraw.roster.validation;

import java.time.LocalDate;
import java.util.List;

/**
 * One problem found in a roster. Fields not relevant to an issue type are null.
 */
public record ValidationIssue(
    Severity severity,
    IssueType type,
    LocalDate date,
    Long processId,
    String brandName,
    String processType,
    Long employeeId,
    String employeeName,
    int required,
    int actual,
    String message,
    List<Long> backupCandidateIds) {
}