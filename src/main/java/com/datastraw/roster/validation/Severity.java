package com.datastraw.roster.validation;

/**
 * MANDATORY = a hard rule is broken (client coverage, double booking...). Must
 * be fixed before publishing.
 * PREFERENCE = a nice-to-have is not met (e.g. preferred weekly off). Only a
 * warning.
 * Coverage always wins over preferences.
 */
public enum Severity {
  MANDATORY, PREFERENCE
}