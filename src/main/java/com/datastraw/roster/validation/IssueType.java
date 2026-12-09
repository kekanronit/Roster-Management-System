package com.datastraw.roster.validation;

public enum IssueType {
  NO_ASSIGNED_EMPLOYEE, // process needs coverage but nobody is assigned to it at all
  NO_COVERAGE, // process needs coverage, assigned people exist, but nobody is working
  UNDERSTAFFED, // some people working, fewer than the minimum
  WORKING_WHILE_ON_LEAVE, // roster says WORK but the employee has approved leave / comp-off
  COVER_NOT_WORKING, // a backup is assigned to cover a day they are not working
  DOUBLE_COVER, // one backup is covering more than one process on the same day
  MISSING_WEEKLY_OFF, // a full week with no day off
  PREFERRED_OFF_NOT_GIVEN // preferred weekly-off day not honoured (preference only)
}