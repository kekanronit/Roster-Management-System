// Runtime validation coverage for roster calendar rules and actual coverage counts.
import { describe, expect, it } from 'vitest'
import { getActualStaff, requiredStaff } from './domain'
import type { HolidayView, ProcessView, RosterView } from './types'

const process: ProcessView = {
  id: 7,
  brandId: 2,
  brand: 'Northstar',
  type: 'CS',
  calendarType: 'ALL_365',
  minStaffWeekday: 3,
  minStaffSunday: 2,
  minStaffHoliday: 1,
  employees: [
    { id: 11, name: 'Avery', primary: true },
    { id: 12, name: 'Blair', primary: true },
    { id: 13, name: 'Casey', primary: false },
  ],
}

const holidays: HolidayView[] = [{ id: 1, date: '2026-07-06', name: 'Founders Day' }]

describe('roster calendar and coverage rules', () => {
  it('uses the special override before holiday and weekday minimums', () => {
    expect(
      requiredStaff(process, '2026-07-06', holidays, [
        {
          id: 1,
          processId: process.id,
          brand: process.brand,
          processType: process.type,
          date: '2026-07-06',
          minStaff: 4,
          reason: 'Launch day',
        },
      ]),
    ).toBe(4)
  })

  it('uses holiday, Sunday, and weekday minimums when no override applies', () => {
    expect(requiredStaff(process, '2026-07-06', holidays, [])).toBe(1)
    expect(requiredStaff(process, '2026-07-05', holidays, [])).toBe(2)
    expect(requiredStaff(process, '2026-07-07', holidays, [])).toBe(3)
  })

  it('counts working primary staff and valid covers without double-counting', () => {
    const roster: RosterView = {
      rosterId: 9,
      year: 2026,
      month: 7,
      status: 'DRAFT',
      days: ['2026-07-07'],
      rows: [
        { employeeId: 11, name: 'Avery', podId: null, podName: null, assignment: '', cells: [{ status: 'WORK', manual: false }] },
        { employeeId: 12, name: 'Blair', podId: null, podName: null, assignment: '', cells: [{ status: 'OFF', manual: false }] },
        { employeeId: 13, name: 'Casey', podId: null, podName: null, assignment: '', cells: [{ status: 'WORK', manual: false }] },
      ],
      covers: [
        { id: 1, processId: process.id, brand: process.brand, processType: process.type, employeeId: 11, employeeName: 'Avery', date: '2026-07-07', note: '' },
        { id: 2, processId: process.id, brand: process.brand, processType: process.type, employeeId: 13, employeeName: 'Casey', date: '2026-07-07', note: '' },
      ],
    }

    expect(getActualStaff(process, roster, 0)).toBe(2)
  })
})
