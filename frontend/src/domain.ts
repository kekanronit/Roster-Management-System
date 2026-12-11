import type {
  CoverageOverrideView,
  HolidayView,
  ProcessView,
  RosterView,
  ValidationResult,
} from './types'

export function issueCount(result: ValidationResult | null, severity: 'MANDATORY' | 'PREFERENCE'): number {
  return result?.issues.filter((issue) => issue.severity === severity).length ?? 0
}

export function monthTitle(month: string): string {
  const [year, value] = month.split('-').map(Number)
  return new Intl.DateTimeFormat('en', { month: 'long', year: 'numeric' }).format(
    new Date(year, value - 1, 1),
  )
}

export function shortDate(value: string): string {
  return new Intl.DateTimeFormat('en', { weekday: 'short', day: 'numeric', month: 'short' }).format(
    new Date(`${value}T00:00:00`),
  )
}

export function statusLetter(value: string): string {
  return (
    {
      WORK: 'W',
      OFF: 'O',
      LEAVE: 'L',
      HOLIDAY: 'H',
      COMP_OFF: 'C',
    }[value] ?? value.slice(0, 1)
  )
}

export function statusLabel(value: string): string {
  return (
    {
      WORK: 'Working',
      OFF: 'Weekly off',
      LEAVE: 'Leave',
      HOLIDAY: 'Public holiday',
      COMP_OFF: 'Comp-off',
    }[value] ?? value
  )
}

export function requiredStaff(
  process: ProcessView,
  date: string,
  holidays: HolidayView[],
  overrides: CoverageOverrideView[],
): number {
  const override = overrides.find(
    (item) => item.processId === process.id && item.date === date,
  )
  if (override) return override.minStaff

  const holiday = holidays.some((item) => item.date === date)
  const day = new Date(`${date}T00:00:00`).getDay()
  const sunday = day === 0

  if (process.calendarType === 'ALL_365') {
    return holiday
      ? process.minStaffHoliday
      : sunday
        ? process.minStaffSunday
        : process.minStaffWeekday
  }
  if (process.calendarType === 'EXCEPT_HOLIDAYS') {
    return holiday ? 0 : sunday ? process.minStaffSunday : process.minStaffWeekday
  }
  return holiday || sunday ? 0 : process.minStaffWeekday
}

export function getActualStaff(process: ProcessView, roster: RosterView, dateIndex: number): number {
  const date = roster.days[dateIndex]
  const workingIds = new Set(
    process.employees
      .filter((employee) => employee.primary)
      .filter((employee) => {
        const row = roster.rows.find((item) => item.employeeId === employee.id)
        return row?.cells[dateIndex]?.status === 'WORK'
      })
      .map((employee) => employee.id),
  )

  roster.covers
    .filter((cover) => cover.processId === process.id && cover.date === date)
    .forEach((cover) => {
      const row = roster.rows.find((item) => item.employeeId === cover.employeeId)
      if (row?.cells[dateIndex]?.status === 'WORK') workingIds.add(cover.employeeId)
    })

  return workingIds.size
}

export function coverageDayData(
  process: ProcessView,
  roster: RosterView,
  holidays: HolidayView[],
  overrides: CoverageOverrideView[],
) {
  return roster.days.map((date, index) => {
    const required = requiredStaff(process, date, holidays, overrides)
    return {
      date,
      required,
      actual: getActualStaff(process, roster, index),
      index,
    }
  })
}
