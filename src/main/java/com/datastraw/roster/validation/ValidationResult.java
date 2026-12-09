package com.datastraw.roster.validation;

import java.util.List;

public record ValidationResult(List<ValidationIssue> issues) {

  public long mandatoryCount() {
    return issues.stream().filter(i -> i.severity() == Severity.MANDATORY).count();
  }

  public long preferenceCount() {
    return issues.stream().filter(i -> i.severity() == Severity.PREFERENCE).count();
  }

  /** A roster can be published only when no mandatory issue is left. */
  public boolean canPublish() {
    return mandatoryCount() == 0;
  }

  public long count(IssueType type) {
    return issues.stream().filter(i -> i.type() == type).count();
  }
}