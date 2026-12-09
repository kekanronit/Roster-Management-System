package com.datastraw.roster.enums;

/** When a process NEEDS coverage (the brand's operating calendar). */
public enum CalendarType {
    ALL_365,              // every day, including Sundays and public holidays
    EXCEPT_HOLIDAYS,      // every day except public holidays
    EXCEPT_SUN_HOLIDAYS   // closed on Sundays and public holidays
}