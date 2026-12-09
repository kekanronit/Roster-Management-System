package com.datastraw.roster.service;

import com.datastraw.roster.api.Dtos;
import com.datastraw.roster.api.NotFoundException;
import com.datastraw.roster.entity.BrandProcess;
import com.datastraw.roster.entity.CoverageOverride;
import com.datastraw.roster.entity.Holiday;
import com.datastraw.roster.repository.BrandProcessRepository;
import com.datastraw.roster.repository.CoverageOverrideRepository;
import com.datastraw.roster.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CalendarReferenceDataService {

    private final HolidayRepository holidays;
    private final BrandProcessRepository processes;
    private final CoverageOverrideRepository overrides;
    private final ReferenceDataService referenceData;

    @Transactional
    public Dtos.HolidayView createHoliday(Dtos.HolidayRequest request) {
        validateHolidayRequest(request);
        if (holidays.existsByDate(request.date())) {
            throw new IllegalArgumentException("A holiday already exists on that date.");
        }
        Holiday holiday = new Holiday();
        holiday.setDate(request.date());
        holiday.setName(request.name().trim());
        holidays.saveAndFlush(holiday);
        return referenceData.holiday(holiday.getId());
    }

    @Transactional
    public Dtos.HolidayView updateHoliday(Long holidayId, Dtos.HolidayRequest request) {
        validateHolidayRequest(request);
        Holiday holiday = holidays.findById(holidayId)
                .orElseThrow(() -> new NotFoundException("Holiday not found: " + holidayId));
        if (holidays.existsByDateAndIdNot(request.date(), holidayId)) {
            throw new IllegalArgumentException("A holiday already exists on that date.");
        }
        holiday.setDate(request.date());
        holiday.setName(request.name().trim());
        holidays.saveAndFlush(holiday);
        return referenceData.holiday(holidayId);
    }

    @Transactional
    public void deleteHoliday(Long holidayId) {
        Holiday holiday = holidays.findById(holidayId)
                .orElseThrow(() -> new NotFoundException("Holiday not found: " + holidayId));
        holidays.delete(holiday);
    }

    @Transactional
    public Dtos.CoverageOverrideView createOverride(Dtos.CoverageOverrideRequest request) {
        validateOverrideRequest(request);
        BrandProcess process = activeProcess(request.processId());
        if (overrides.existsByProcessIdAndDate(process.getId(), request.date())) {
            throw new IllegalArgumentException("A coverage override already exists for that process and date.");
        }
        CoverageOverride override = new CoverageOverride();
        override.setProcess(process);
        applyOverrideRequest(override, request);
        overrides.saveAndFlush(override);
        return referenceData.coverageOverride(override.getId());
    }

    @Transactional
    public Dtos.CoverageOverrideView updateOverride(
            Long overrideId, Dtos.CoverageOverrideRequest request) {
        validateOverrideRequest(request);
        CoverageOverride override = overrides.findById(overrideId)
                .orElseThrow(() -> new NotFoundException("Coverage override not found: " + overrideId));
        BrandProcess process = activeProcess(request.processId());
        if (overrides.existsByProcessIdAndDateAndIdNot(process.getId(), request.date(), overrideId)) {
            throw new IllegalArgumentException("A coverage override already exists for that process and date.");
        }
        override.setProcess(process);
        applyOverrideRequest(override, request);
        overrides.saveAndFlush(override);
        return referenceData.coverageOverride(overrideId);
    }

    @Transactional
    public void deleteOverride(Long overrideId) {
        CoverageOverride override = overrides.findById(overrideId)
                .orElseThrow(() -> new NotFoundException("Coverage override not found: " + overrideId));
        overrides.delete(override);
    }

    private BrandProcess activeProcess(Long processId) {
        BrandProcess process = processes.findByIdWithBrand(processId)
                .orElseThrow(() -> new NotFoundException("Process not found: " + processId));
        if (!process.getBrand().isActive()) {
            throw new IllegalArgumentException("An override cannot be created for an inactive brand.");
        }
        return process;
    }

    private void applyOverrideRequest(CoverageOverride override, Dtos.CoverageOverrideRequest request) {
        override.setDate(request.date());
        override.setMinStaff(request.minStaff());
        override.setReason(request.reason() == null || request.reason().isBlank() ? null : request.reason().trim());
    }

    private void validateHolidayRequest(Dtos.HolidayRequest request) {
        if (request == null || request.date() == null || request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Holiday date and name are required.");
        }
        if (request.name().trim().length() > 120) {
            throw new IllegalArgumentException("Holiday name must be 120 characters or fewer.");
        }
    }

    private void validateOverrideRequest(Dtos.CoverageOverrideRequest request) {
        if (request == null || request.processId() == null || request.date() == null) {
            throw new IllegalArgumentException("processId and date are required.");
        }
        if (request.minStaff() < 0) {
            throw new IllegalArgumentException("Override minimum staffing cannot be negative.");
        }
        if (request.reason() != null && request.reason().length() > 255) {
            throw new IllegalArgumentException("Override reason must be 255 characters or fewer.");
        }
    }
}
