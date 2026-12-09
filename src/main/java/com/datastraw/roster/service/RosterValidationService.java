package com.datastraw.roster.service;

import com.datastraw.roster.api.NotFoundException;
import com.datastraw.roster.entity.LeaveRecord;
import com.datastraw.roster.entity.Roster;
import com.datastraw.roster.entity.RosterEntry;
import com.datastraw.roster.enums.EntryStatus;
import com.datastraw.roster.repository.*;
import com.datastraw.roster.logic.CoverageContext;
import com.datastraw.roster.validation.RosterData;
import com.datastraw.roster.validation.RosterValidator;
import com.datastraw.roster.validation.ValidationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Loads a stored roster and runs the validator on it. */
@Service
@RequiredArgsConstructor
public class RosterValidationService {

  private final RosterRepository rosters;
  private final EmployeeRepository employees;
  private final BrandProcessRepository processes;
  private final AssignmentRepository assignments;
  private final RosterEntryRepository entries;
  private final CoverAssignmentRepository covers;
  private final CoverageContextLoader contextLoader;
  private final RosterValidator validator;

  @Transactional(readOnly = true)
  public ValidationResult validate(Long rosterId) {
    Roster roster = rosters.findById(rosterId)
        .orElseThrow(() -> new NotFoundException("Roster not found: " + rosterId));
    YearMonth ym = YearMonth.of(roster.getYear(), roster.getMonth());
    LocalDate from = ym.atDay(1);
    LocalDate to = ym.atEndOfMonth();

    return validator.validate(loadData(rosterId, from, to, null), contextLoader.load(from, to));
  }

  @Transactional(readOnly = true)
  public ValidationResult validateWithLeave(Long rosterId, LeaveRecord leave) {
    Roster roster = rosters.findById(rosterId)
        .orElseThrow(() -> new NotFoundException("Roster not found: " + rosterId));
    YearMonth ym = YearMonth.of(roster.getYear(), roster.getMonth());
    LocalDate from = ym.atDay(1);
    LocalDate to = ym.atEndOfMonth();

    return validator.validate(loadData(rosterId, from, to, leave), contextLoader.load(from, to));
  }

  private RosterData loadData(Long rosterId, LocalDate from, LocalDate to, LeaveRecord hypotheticalLeave) {
    List<RosterEntry> rosterEntries = entries.findByRosterIdWithEmployee(rosterId);
    if (hypotheticalLeave != null) {
      rosterEntries = rosterEntries.stream()
          .map(entry -> simulateLeave(entry, hypotheticalLeave))
          .toList();
    }

    return new RosterData(
        employees.findAllWithPod(),
        processes.findAllWithActiveBrand(),
        assignments.findAllWithDetails(),
        rosterEntries,
        covers.findByRosterIdWithDetails(rosterId),
        from, to);
  }

  private RosterEntry simulateLeave(RosterEntry original, LeaveRecord leave) {
    if (!original.getEmployee().getId().equals(leave.getEmployee().getId())
        || original.getDate().isBefore(leave.getStartDate())
        || original.getDate().isAfter(leave.getEndDate())
        || original.getStatus() != EntryStatus.WORK
        || original.isManualEdit()) {
      return original;
    }

    RosterEntry simulated = new RosterEntry();
    simulated.setEmployee(original.getEmployee());
    simulated.setDate(original.getDate());
    simulated.setStatus(leave.getType() == com.datastraw.roster.enums.LeaveType.LEAVE
        ? EntryStatus.LEAVE
        : EntryStatus.COMP_OFF);
    simulated.setManualEdit(false);
    return simulated;
  }
}