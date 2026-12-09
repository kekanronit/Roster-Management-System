package com.datastraw.roster.service;

import com.datastraw.roster.logic.CoverageContext;
import com.datastraw.roster.repository.CoverageOverrideRepository;
import com.datastraw.roster.repository.HolidayRepository;
import com.datastraw.roster.repository.LeaveRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Loads holidays, overrides and leaves for a date range into an in-memory
 * context.
 */
@Service
@RequiredArgsConstructor
public class CoverageContextLoader {

  private final HolidayRepository holidays;
  private final CoverageOverrideRepository overrides;
  private final LeaveRecordRepository leaves;

  @Transactional(readOnly = true)
  public CoverageContext load(LocalDate from, LocalDate to) {
    return CoverageContext.of(
        holidays.findByDateBetween(from, to),
        overrides.findBetween(from, to),
        leaves.findOverlapping(from, to));
  }
}