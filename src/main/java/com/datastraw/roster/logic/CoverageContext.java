package com.datastraw.roster.logic;

import com.datastraw.roster.entity.CoverageOverride;
import com.datastraw.roster.entity.Holiday;
import com.datastraw.roster.entity.LeaveRecord;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Everything the calculator needs to know about a date range, held in memory.
 * Load it once per request, then ask thousands of questions without touching the DB.
 */
public class CoverageContext {

    private final Set<LocalDate> holidays;
    private final Map<Long, Map<LocalDate, Integer>> overridesByProcess;
    private final Map<Long, List<LeaveRecord>> leavesByEmployee;

    public CoverageContext(Set<LocalDate> holidays,
                           Map<Long, Map<LocalDate, Integer>> overridesByProcess,
                           Map<Long, List<LeaveRecord>> leavesByEmployee) {
        this.holidays = holidays;
        this.overridesByProcess = overridesByProcess;
        this.leavesByEmployee = leavesByEmployee;
    }

    public static CoverageContext empty() {
        return new CoverageContext(new HashSet<>(), new HashMap<>(), new HashMap<>());
    }

    public static CoverageContext of(Collection<Holiday> holidays,
                                     Collection<CoverageOverride> overrides,
                                     Collection<LeaveRecord> leaves) {
        Set<LocalDate> h = holidays.stream().map(holiday -> holiday.getDate()).collect(Collectors.toSet());

        Map<Long, Map<LocalDate, Integer>> o = new HashMap<>();
        for (CoverageOverride x : overrides) {
            o.computeIfAbsent(x.getProcess().getId(), k -> new HashMap<>())
             .put(x.getDate(), x.getMinStaff());
        }

        Map<Long, List<LeaveRecord>> l = new HashMap<>();
        for (LeaveRecord x : leaves) {
            l.computeIfAbsent(x.getEmployee().getId(), k -> new ArrayList<>()).add(x);
        }
        return new CoverageContext(h, o, l);
    }

    public boolean isHoliday(LocalDate date) {
        return holidays.contains(date);
    }

    public Optional<Integer> overrideFor(Long processId, LocalDate date) {
        Map<LocalDate, Integer> m = overridesByProcess.get(processId);
        return m == null ? Optional.empty() : Optional.ofNullable(m.get(date));
    }

    public List<LeaveRecord> leavesOf(Long employeeId) {
        return leavesByEmployee.getOrDefault(employeeId, List.of());
    }
}