export type EntryStatus = 'WORK' | 'OFF' | 'LEAVE' | 'HOLIDAY' | 'COMP_OFF'
export type LeaveType = 'LEAVE' | 'COMP_OFF'
export type ProcessType = 'CS' | 'ACC' | 'NDR' | 'RETENTION' | 'OTHER'
export type CalendarType = 'ALL_365' | 'EXCEPT_HOLIDAYS' | 'EXCEPT_SUN_HOLIDAYS'

export interface Cell {
  status: EntryStatus
  manual: boolean
}

export interface RosterRow {
  employeeId: number
  name: string
  podId: number | null
  podName: string | null
  assignment: string
  cells: Cell[]
}

export interface CoverView {
  id: number
  processId: number
  brand: string
  processType: ProcessType
  employeeId: number
  employeeName: string
  date: string
  note: string
}

export interface RosterView {
  rosterId: number
  year: number
  month: number
  status: 'DRAFT' | 'APPROVED' | 'PUBLISHED'
  days: string[]
  rows: RosterRow[]
  covers: CoverView[]
}

export interface ValidationIssue {
  severity: 'MANDATORY' | 'PREFERENCE'
  type: string
  date: string | null
  processId: number | null
  brandName: string | null
  processType: string | null
  employeeId: number | null
  employeeName: string | null
  required: number
  actual: number
  message: string
  backupCandidateIds: number[] | null
}

export interface ValidationResult {
  issues: ValidationIssue[]
}

export interface GenerationResponse {
  roster: RosterView
  conflicts: unknown[]
  validation: ValidationResult
}

export interface RosterChangeResponse {
  roster: RosterView
  validation: ValidationResult
}

export interface AssignmentView {
  assignmentId: number
  processId: number
  brand: string
  processType: ProcessType
  primary: boolean
}

export interface EmployeeView {
  id: number
  name: string
  email: string | null
  podId: number | null
  podName: string | null
  preferredWeeklyOff: string | null
  active: boolean
  assignments: AssignmentView[]
}

export interface ProcessEmployee {
  id: number
  name: string
  primary: boolean
}

export interface ProcessView {
  id: number
  brandId: number
  brand: string
  type: ProcessType
  calendarType: CalendarType
  minStaffWeekday: number
  minStaffSunday: number
  minStaffHoliday: number
  employees: ProcessEmployee[]
}

export interface BrandView {
  id: number
  name: string
  active: boolean
  singleResource: boolean
  processes: ProcessView[]
}

export interface PodView {
  id: number
  name: string
  leadId: number | null
  leadName: string | null
  employeeCount: number
}

export interface HolidayView {
  id: number
  date: string
  name: string
}

export interface CoverageOverrideView {
  id: number
  processId: number
  brand: string
  processType: ProcessType
  date: string
  minStaff: number
  reason: string | null
}

export interface LeaveView {
  id: number
  employeeId: number
  employeeName: string
  startDate: string
  endDate: string
  type: LeaveType
  reason: string | null
}

export interface MonthImpact {
  year: number
  month: number
  result: string
  newGaps: ValidationIssue[]
  validation: ValidationResult
}

export interface LeaveImpact {
  leaveId: number
  employeeId: number
  employeeName: string
  startDate: string
  endDate: string
  type: LeaveType
  impacts: MonthImpact[]
}

export interface EmployeeRequest {
  name: string
  email: string | null
  podId: number | null
  preferredWeeklyOff: string | null
  active: boolean
}

export interface BrandRequest {
  name: string
  active: boolean
}

export interface ProcessRequest {
  brandId: number
  type: ProcessType
  calendarType: CalendarType
  minStaffWeekday: number
  minStaffSunday: number
  minStaffHoliday: number
}

export interface AssignmentRequest {
  employeeId: number
  processId: number
  primary: boolean
}

export interface PodRequest {
  name: string
  leadId: number | null
}

export interface HolidayRequest {
  date: string
  name: string
}

export interface CoverageOverrideRequest {
  processId: number
  date: string
  minStaff: number
  reason: string | null
}

export interface LeaveRequest {
  employeeId: number
  startDate: string
  endDate: string
  type: LeaveType
  reason: string | null
}
