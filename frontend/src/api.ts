import type {
  AssignmentRequest,
  AssignmentView,
  BrandRequest,
  BrandView,
  CalendarType,
  CoverageOverrideRequest,
  CoverageOverrideView,
  EmployeeRequest,
  EmployeeView,
  GenerationResponse,
  HolidayRequest,
  HolidayView,
  LeaveImpact,
  LeaveRequest,
  LeaveType,
  LeaveView,
  PodRequest,
  PodView,
  ProcessRequest,
  ProcessView,
  RosterChangeResponse,
  RosterView,
  ValidationResult,
} from './types'

const API_BASE = (import.meta.env.VITE_API_BASE_URL ?? '/api').replace(/\/$/, '')

export class ApiError extends Error {
  readonly status: number

  constructor(
    message: string,
    status: number,
  ) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

export async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers: {
      ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
      ...init?.headers,
    },
  })

  const text = await response.text()
  let payload: unknown
  if (text) {
    try {
      payload = JSON.parse(text)
    } catch {
      if (response.ok) {
        throw new Error(`Server returned a non-JSON response (HTTP ${response.status}).`)
      }
      payload = text
    }
  }

  if (!response.ok) {
    const message =
      typeof payload === 'object' && payload !== null && 'message' in payload
        ? String(payload.message)
        : typeof payload === 'string' && payload.trim()
          ? payload
          : `Request failed (${response.status})`
    throw new ApiError(message, response.status)
  }

  return payload as T
}

function jsonBody(value: unknown): Pick<RequestInit, 'method' | 'body'> {
  return { method: 'POST', body: JSON.stringify(value) }
}

function putBody(value: unknown): Pick<RequestInit, 'method' | 'body'> {
  return { method: 'PUT', body: JSON.stringify(value) }
}

export const getEmployees = () => request<EmployeeView[]>('/employees')
export const createEmployee = (body: EmployeeRequest) =>
  request<EmployeeView>('/employees', jsonBody(body))
export const updateEmployee = (id: number, body: EmployeeRequest) =>
  request<EmployeeView>(`/employees/${id}`, putBody(body))
export const deactivateEmployee = (id: number) =>
  request<EmployeeView>(`/employees/${id}`, { method: 'DELETE' })

export const getBrands = () => request<BrandView[]>('/brands')
export const createBrand = (body: BrandRequest) => request<BrandView>('/brands', jsonBody(body))
export const updateBrand = (id: number, body: BrandRequest) =>
  request<BrandView>(`/brands/${id}`, putBody(body))
export const deactivateBrand = (id: number) =>
  request<BrandView>(`/brands/${id}`, { method: 'DELETE' })

export const getProcesses = () => request<ProcessView[]>('/processes')
export const createProcess = (body: ProcessRequest) =>
  request<ProcessView>('/processes', jsonBody(body))
export const updateProcess = (id: number, body: ProcessRequest) =>
  request<ProcessView>(`/processes/${id}`, putBody(body))
export const deleteProcess = (id: number) =>
  request<void>(`/processes/${id}`, { method: 'DELETE' })

export const createAssignment = (body: AssignmentRequest) =>
  request<AssignmentView>('/assignments', jsonBody(body))
export const updateAssignment = (id: number, body: AssignmentRequest) =>
  request<AssignmentView>(`/assignments/${id}`, putBody(body))
export const deleteAssignment = (id: number) =>
  request<void>(`/assignments/${id}`, { method: 'DELETE' })

export const getPods = () => request<PodView[]>('/pods')
export const createPod = (body: PodRequest) => request<PodView>('/pods', jsonBody(body))
export const updatePod = (id: number, body: PodRequest) =>
  request<PodView>(`/pods/${id}`, putBody(body))
export const deletePod = (id: number) => request<void>(`/pods/${id}`, { method: 'DELETE' })

export const getHolidays = (from?: string, to?: string) =>
  request<HolidayView[]>(`/holidays${from && to ? `?from=${from}&to=${to}` : ''}`)
export const createHoliday = (body: HolidayRequest) =>
  request<HolidayView>('/holidays', jsonBody(body))
export const updateHoliday = (id: number, body: HolidayRequest) =>
  request<HolidayView>(`/holidays/${id}`, putBody(body))
export const deleteHoliday = (id: number) =>
  request<void>(`/holidays/${id}`, { method: 'DELETE' })

export const getOverrides = (from?: string, to?: string) =>
  request<CoverageOverrideView[]>(
    `/coverage-overrides${from && to ? `?from=${from}&to=${to}` : ''}`,
  )
export const createOverride = (body: CoverageOverrideRequest) =>
  request<CoverageOverrideView>('/coverage-overrides', jsonBody(body))
export const updateOverride = (id: number, body: CoverageOverrideRequest) =>
  request<CoverageOverrideView>(`/coverage-overrides/${id}`, putBody(body))
export const deleteOverride = (id: number) =>
  request<void>(`/coverage-overrides/${id}`, { method: 'DELETE' })

export const getLeaves = (employeeId?: number) =>
  request<LeaveView[]>(`/leaves${employeeId ? `?employeeId=${employeeId}` : ''}`)
export const createLeave = (body: LeaveRequest) => request<LeaveImpact>('/leaves', jsonBody(body))
export const updateLeave = (id: number, body: LeaveRequest) =>
  request<LeaveImpact>(`/leaves/${id}`, putBody(body))

export const getRoster = (year: number, month: number) =>
  request<RosterView>(`/rosters/${year}/${month}`)
export const generateRoster = (year: number, month: number) =>
  request<GenerationResponse>(`/rosters/${year}/${month}/generate`, { method: 'POST' })
export const validateRoster = (id: number) =>
  request<ValidationResult>(`/rosters/${id}/validation`)
export const editRosterEntry = (
  rosterId: number,
  employeeId: number,
  date: string,
  status: string,
) =>
  request<RosterChangeResponse>(`/rosters/${rosterId}/entries`, {
    method: 'PUT',
    body: JSON.stringify({ employeeId, date, status }),
  })
export const addCover = (rosterId: number, processId: number, employeeId: number, date: string) =>
  request<RosterChangeResponse>(`/rosters/${rosterId}/covers`, {
    method: 'POST',
    body: JSON.stringify({ processId, employeeId, date }),
  })
export const removeCover = (rosterId: number, coverId: number) =>
  request<RosterChangeResponse>(`/rosters/${rosterId}/covers/${coverId}`, { method: 'DELETE' })
export const publishRoster = (rosterId: number) =>
  request<{ status: string; validation: ValidationResult }>(`/rosters/${rosterId}/publish`, {
    method: 'POST',
  })

export const processTypes = ['CS', 'ACC', 'NDR', 'RETENTION', 'OTHER'] as const
export const calendarTypes: { value: CalendarType; label: string }[] = [
  { value: 'ALL_365', label: 'Every day (including Sundays and holidays)' },
  { value: 'EXCEPT_HOLIDAYS', label: 'Every day except public holidays' },
  { value: 'EXCEPT_SUN_HOLIDAYS', label: 'Except Sundays and public holidays' },
]
export const leaveTypes: { value: LeaveType; label: string }[] = [
  { value: 'LEAVE', label: 'Leave' },
  { value: 'COMP_OFF', label: 'Comp-off' },
]
