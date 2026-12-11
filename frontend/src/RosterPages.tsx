import { useEffect, useMemo, useState } from 'react'
import { ArrowDownToLine, ArrowRight, CalendarRange, Check, ChevronDown, CircleAlert, LoaderCircle, Sparkles, X } from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import {
  addCover,
  editRosterEntry,
  getBrands,
  getEmployees,
  getHolidays,
  getOverrides,
  getProcesses,
  validateRoster,
} from './api'
import { useWorkspace } from './workspace'
import { coverageDayData, issueCount, monthTitle, shortDate, statusLabel, statusLetter } from './domain'
import type {
  BrandView,
  EmployeeView,
  EntryStatus,
  HolidayView,
  ProcessView,
  RosterRow,
  RosterView,
  ValidationIssue,
  ValidationResult,
} from './types'

const entryStatuses: EntryStatus[] = ['WORK', 'OFF', 'LEAVE', 'HOLIDAY', 'COMP_OFF']

function useReferenceData() {
  const [employees, setEmployees] = useState<EmployeeView[]>([])
  const [brands, setBrands] = useState<BrandView[]>([])
  const [processes, setProcesses] = useState<ProcessView[]>([])
  const [holidays, setHolidays] = useState<HolidayView[]>([])
  const [overrides, setOverrides] = useState<Awaited<ReturnType<typeof getOverrides>>>([])
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    Promise.all([getEmployees(), getBrands(), getProcesses(), getHolidays(), getOverrides()])
      .then(([employeeList, brandList, processList, holidayList, overrideList]) => {
        if (!active) return
        setEmployees(employeeList)
        setBrands(brandList)
        setProcesses(processList)
        setHolidays(holidayList)
        setOverrides(overrideList)
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Could not load reference data.')
      })
    return () => {
      active = false
    }
  }, [])

  return { employees, brands, processes, holidays, overrides, error }
}

function PageLoading({ message = 'Loading roster data…' }: { message?: string }) {
  return (
    <div className="loading-state">
      <LoaderCircle size={20} className="spin" />
      {message}
    </div>
  )
}

function PageError({ message }: { message: string }) {
  return (
    <div className="alert alert-error" role="alert">
      <CircleAlert size={18} />
      <span>{message}</span>
    </div>
  )
}

function StatCard({
  label,
  value,
  detail,
  tone = 'default',
}: {
  label: string
  value: string | number
  detail: string
  tone?: 'default' | 'red' | 'amber' | 'green'
}) {
  return (
    <article className={`stat-card stat-${tone}`}>
      <div className="stat-label">{label}</div>
      <div className="stat-value">{value}</div>
      <div className="stat-detail">{detail}</div>
    </article>
  )
}

function IssueCard({ issue, onClick }: { issue: ValidationIssue; onClick?: () => void }) {
  return (
    <article
      className={`issue-card ${issue.severity === 'MANDATORY' ? 'issue-mandatory' : 'issue-preference'} ${onClick ? 'issue-clickable' : ''}`}
      onClick={onClick}
      role={onClick ? 'button' : undefined}
      tabIndex={onClick ? 0 : undefined}
      onKeyDown={(event) => {
        if (onClick && (event.key === 'Enter' || event.key === ' ')) onClick()
      }}
    >
      <div className="issue-leading">
        <span className={`badge ${issue.severity === 'MANDATORY' ? 'badge-red' : 'badge-amber'}`}>
          {issue.severity}
        </span>
      </div>
      <div className="issue-copy">
        <strong>
          {issue.brandName ? `${issue.brandName} · ${issue.processType} · ` : ''}
          {issue.date ? shortDate(issue.date) : issue.employeeName ?? issue.type.replaceAll('_', ' ')}
        </strong>
        <p>{issue.message}</p>
      </div>
      <div className="issue-action">{issue.severity === 'MANDATORY' ? 'Suggest fix' : 'Review'} <ArrowRight size={14} /></div>
    </article>
  )
}

export function DashboardPage() {
  const { month, roster, validation, loadingRoster, notify } = useWorkspace()
  const { employees, brands, processes, holidays, overrides, error } = useReferenceData()
  const [loadedValidation, setLoadedValidation] = useState<{
    roster: RosterView
    result: ValidationResult
  } | null>(null)

  useEffect(() => {
    let active = true
    if (!roster || validation) return
    validateRoster(roster.rosterId)
      .then((result) => {
        if (active) setLoadedValidation({ roster, result })
      })
      .catch((error: unknown) => {
        if (active) notify(error instanceof Error ? error.message : 'Could not load roster validation.', 'error')
      })
    return () => {
      active = false
    }
  }, [notify, roster, validation])

  const checked = validation
    ?? (loadedValidation?.roster === roster ? loadedValidation.result : null)
  const activeEmployees = employees.filter((employee) => employee.active)
  const activeBrands = brands.filter((brand) => brand.active)
  const issues = checked?.issues ?? []
  const mandatory = issues.filter((issue) => issue.severity === 'MANDATORY')
  const preferences = issues.filter((issue) => issue.severity === 'PREFERENCE')
  const coverageDays = roster
    ? processes
        .filter((process) => activeBrands.some((brand) => brand.id === process.brandId))
        .flatMap((process) => coverageDayData(process, roster, holidays, overrides))
        .filter((day) => day.required > 0)
    : []
  const coveragePercent = coverageDays.length
    ? Math.round((coverageDays.filter((day) => day.actual >= day.required).length / coverageDays.length) * 100)
    : 0

  if (error) return <PageError message={error} />

  return (
    <div className="page-stack">
      <section className="stats-grid">
        <StatCard label="Employees" value={activeEmployees.length} detail={`Across ${new Set(activeEmployees.map((employee) => employee.podId).filter(Boolean)).size} pods`} />
        <StatCard label="Brands" value={activeBrands.length} detail={`${processes.length} active processes`} />
        <StatCard label="Mandatory issues" value={loadingRoster ? '—' : mandatory.length} detail={mandatory.length ? 'Must fix before publishing' : 'No blocking issues'} tone={mandatory.length ? 'red' : 'green'} />
        <StatCard label="Warnings" value={loadingRoster ? '—' : preferences.length} detail="Employee preferences not met" tone={preferences.length ? 'amber' : 'default'} />
      </section>

      <div className="dashboard-columns">
        <section className="panel problems-panel">
          <div className="panel-heading">
            <div>
              <h2>Top problems</h2>
              <p>{roster ? `${monthTitle(month)} · ${roster.status.toLowerCase()} roster` : 'Generate a roster to see validation results'}</p>
            </div>
            {roster && <Link className="text-link" to="/conflicts">View all issues <ArrowRight size={14} /></Link>}
          </div>
          {loadingRoster ? (
            <PageLoading />
          ) : !roster ? (
            <div className="empty-inline">
              <CalendarRange size={22} />
              <span>No roster exists for {monthTitle(month)} yet. Use Generate Roster to create one.</span>
            </div>
          ) : issues.length ? (
            <div className="issue-list">
              {issues.slice(0, 6).map((issue, index) => (
                <IssueCard key={`${issue.type}-${issue.date}-${issue.processId}-${index}`} issue={issue} />
              ))}
            </div>
          ) : (
            <div className="empty-inline success-empty"><Check size={20} /> All checks passed for this roster.</div>
          )}
        </section>

        <div className="dashboard-aside">
          <section className="panel workflow-panel">
            <div className="panel-heading compact-heading"><h2>Roster workflow</h2></div>
            <div className="workflow-steps">
              <div className={`workflow-step ${roster ? 'step-done' : ''}`}><span /> <div><strong>Generated</strong><small>{roster ? 'Roster ready to review' : 'Not started'}</small></div></div>
              <div className={`workflow-step ${roster && checked ? 'step-current' : ''}`}><span /> <div><strong>Validate & resolve gaps</strong><small>{roster ? `${mandatory.length} mandatory issues remaining` : 'Waiting for roster'}</small></div></div>
              <div className="workflow-step"><span /> <div><strong>Pod lead approval</strong><small>Pending</small></div></div>
              <div className={`workflow-step ${roster?.status === 'PUBLISHED' ? 'step-done' : ''}`}><span /> <div><strong>Published</strong><small>{roster?.status === 'PUBLISHED' ? 'Live for the team' : 'Pending'}</small></div></div>
            </div>
          </section>
          <section className="panel coverage-health">
            <div className="panel-heading compact-heading"><h2>Coverage health</h2><span className="muted">{monthTitle(month)}</span></div>
            <div className="health-number">{roster ? `${coveragePercent}%` : '—'}</div>
            <p>of required process-days covered</p>
            <div className="progress-track"><div style={{ width: `${coveragePercent}%` }} /></div>
            <div className="health-footer">
              <Link className="button button-outline" to="/roster">Open roster</Link>
              <Link className="button button-primary" to="/conflicts">Resolve issues</Link>
            </div>
          </section>
        </div>
      </div>
      <div className="dashboard-footnote">Roster status and health are calculated from the selected month’s saved schedule and validation.</div>
    </div>
  )
}

const viewOptions = ['Company', 'Pod', 'Brand', 'Process', 'Employee'] as const
type RosterViewMode = (typeof viewOptions)[number]

export function RosterPage() {
  const { month, roster, loadingRoster, setRoster, notify, validation } = useWorkspace()
  const { employees, brands, processes } = useReferenceData()
  const [view, setView] = useState<RosterViewMode>('Company')
  const [filter, setFilter] = useState('all')
  const [savingCell, setSavingCell] = useState('')

  const employeeMap = useMemo(() => new Map(employees.map((employee) => [employee.id, employee])), [employees])
  const filteredRows = useMemo(() => {
    if (!roster || filter === 'all') return roster?.rows ?? []
    return roster.rows.filter((row) => {
      const employee = employeeMap.get(row.employeeId)
      if (view === 'Pod') return String(row.podId ?? 'none') === filter
      if (view === 'Brand') return employee?.assignments.some((assignment) => assignment.brand === filter) ?? false
      if (view === 'Process') return employee?.assignments.some((assignment) => String(assignment.processId) === filter) ?? false
      if (view === 'Employee') return String(row.employeeId) === filter
      return true
    })
  }, [employeeMap, filter, roster, view])

  const handleEdit = async (row: RosterRow, date: string, value: EntryStatus) => {
    if (!roster) return
    const key = `${row.employeeId}-${date}`
    setSavingCell(key)
    try {
      const result = await editRosterEntry(roster.rosterId, row.employeeId, date, value)
      setRoster(result.roster)
      notify(`${row.name} updated for ${shortDate(date)}.`, 'success')
    } catch (error) {
      notify(error instanceof Error ? error.message : 'Could not update roster entry.', 'error')
    } finally {
      setSavingCell('')
    }
  }

  const downloadCsv = () => {
    if (!roster) return
    const rows = [
      ['Employee', 'Pod', ...roster.days],
      ...filteredRows.map((row) => [
        row.name,
        row.podName ?? '',
        ...row.cells.map((cell) => cell.status),
      ]),
    ]
    const csv = rows.map((row) => row.map((field) => `"${String(field).replaceAll('"', '""')}"`).join(',')).join('\r\n')
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = `roster-${month}.csv`
    anchor.click()
    URL.revokeObjectURL(url)
  }

  const filterOptions =
    view === 'Pod'
      ? [...new Map((roster?.rows ?? []).filter((row) => row.podId).map((row) => [String(row.podId), row.podName ?? 'Pod'])).entries()].map(([value, label]) => ({ value, label }))
      : view === 'Brand'
        ? brands.map((brand) => ({ value: brand.name, label: brand.name }))
        : view === 'Process'
          ? processes.map((process) => ({ value: String(process.id), label: `${process.brand} · ${process.type}` }))
          : view === 'Employee'
            ? (roster?.rows ?? []).map((row) => ({ value: String(row.employeeId), label: row.name }))
            : []

  if (loadingRoster) return <PageLoading />
  if (!roster) {
    return (
      <div className="panel empty-panel">
        <CalendarRange size={32} />
        <h2>No roster for {monthTitle(month)}</h2>
        <p>Generate this month’s roster to review assignments, make edits, and validate coverage.</p>
      </div>
    )
  }

  const issueDates = new Set(
    (validation?.issues ?? []).filter((issue) => issue.severity === 'MANDATORY' && issue.date).map((issue) => issue.date),
  )

  return (
    <div className="page-stack">
      <section className="panel roster-panel">
        <div className="roster-toolbar">
          <div className="segmented-control" role="tablist" aria-label="Roster view">
            {viewOptions.map((option) => (
              <button
                key={option}
                role="tab"
                aria-selected={view === option}
                className={view === option ? 'segment-active' : ''}
                onClick={() => {
                  setView(option)
                  setFilter('all')
                }}
              >
                {option}
              </button>
            ))}
          </div>
          <div className="roster-filters">
            {view !== 'Company' && (
              <select aria-label={`Filter by ${view.toLowerCase()}`} value={filter} onChange={(event) => setFilter(event.target.value)}>
                <option value="all">{view === 'Pod' ? 'Pod: All' : `${view}: All`}</option>
                {filterOptions.map((option) => <option value={option.value} key={option.value}>{option.label}</option>)}
              </select>
            )}
            {validation && (
              <>
                <span className="badge badge-red">{issueCount(validation, 'MANDATORY')} mandatory</span>
                <span className="badge badge-amber">{issueCount(validation, 'PREFERENCE')} warnings</span>
              </>
            )}
            <button className="button button-outline" onClick={downloadCsv}><ArrowDownToLine size={15} /> Export CSV</button>
          </div>
        </div>

        <div className="roster-table-scroll">
          <table className="roster-table">
            <thead>
              <tr>
                <th className="employee-column">EMPLOYEE · POD</th>
                {roster.days.map((date) => (
                  <th key={date} className={issueDates.has(date) ? 'date-issue' : ''}>
                    <span>{new Intl.DateTimeFormat('en', { weekday: 'narrow' }).format(new Date(`${date}T00:00:00`))}</span>
                    <strong>{Number(date.slice(8, 10))}</strong>
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {filteredRows.map((row) => (
                <tr key={row.employeeId}>
                  <td className="employee-column">
                    <strong>{row.name}</strong>
                    <small>{row.assignment || row.podName || 'Unassigned'}</small>
                  </td>
                  {row.cells.map((cell, index) => {
                    const date = roster.days[index]
                    const key = `${row.employeeId}-${date}`
                    return (
                      <td key={date} className={issueDates.has(date) ? 'date-issue' : ''}>
                        <select
                          className={`cell-select status-${cell.status.toLowerCase()} ${cell.manual ? 'cell-manual' : ''}`}
                          aria-label={`${row.name} ${date} ${statusLabel(cell.status)}`}
                          title={`${row.name} · ${shortDate(date)} · ${statusLabel(cell.status)}${cell.manual ? ' · manually edited' : ''}`}
                          value={cell.status}
                          disabled={savingCell === key || roster.status === 'PUBLISHED'}
                          onChange={(event) => void handleEdit(row, date, event.target.value as EntryStatus)}
                        >
                          {entryStatuses.map((status) => <option value={status} key={status}>{statusLetter(status)}</option>)}
                        </select>
                      </td>
                    )
                  })}
                </tr>
              ))}
              {!filteredRows.length && (
                <tr><td className="table-empty" colSpan={roster.days.length + 1}>No employees match this filter.</td></tr>
              )}
              <tr className="coverage-row">
                <td className="employee-column"><strong>Coverage check</strong><small>Required process-days</small></td>
                {roster.days.map((date) => (
                  <td key={date} className={issueDates.has(date) ? 'coverage-fail' : 'coverage-ok'}>
                    {issueDates.has(date) ? <span>!</span> : <Check size={13} />}
                  </td>
                ))}
              </tr>
            </tbody>
          </table>
        </div>
        <div className="roster-footer">
          <span>Showing {filteredRows.length} of {roster.rows.length} employees · click a cell to edit its status</span>
          <div className="legend">
            <span><i className="legend-work" /> Working</span>
            <span><i className="legend-off" /> Weekly off</span>
            <span><i className="legend-leave" /> Leave</span>
            <span><i className="legend-holiday" /> Holiday</span>
            <span><i className="legend-compoff" /> Comp-off</span>
          </div>
        </div>
      </section>
      {roster.status === 'PUBLISHED' && <div className="alert alert-info"><CircleAlert size={17} /> This roster is published and can no longer be edited.</div>}
    </div>
  )
}

export function BrandCoveragePage() {
  const { month, roster, loadingRoster } = useWorkspace()
  const { brands, processes, holidays, overrides, error } = useReferenceData()
  const [brandChoice, setBrandChoice] = useState<number | null>(null)
  const [selectedProcessId, setSelectedProcessId] = useState<number | null>(null)
  const navigate = useNavigate()

  const selectedBrandId = brandChoice ?? brands.find((brand) => brand.active)?.id ?? brands[0]?.id ?? null

  const brandProcesses = processes.filter((process) => process.brandId === selectedBrandId)
  const selectedProcess = brandProcesses.find((process) => process.id === selectedProcessId) ?? brandProcesses[0]
  const brand = brands.find((item) => item.id === selectedBrandId)
  const dayRows = roster && selectedProcess ? coverageDayData(selectedProcess, roster, holidays, overrides) : []

  if (error) return <PageError message={error} />
  if (loadingRoster) return <PageLoading />
  if (!roster) return <div className="panel empty-panel"><CalendarRange size={32} /><h2>Generate a roster first</h2><p>Brand coverage is calculated from the selected month’s saved roster.</p></div>

  return (
    <div className="page-stack">
      <section className="coverage-switcher">
        <div className="segmented-control">
          <button onClick={() => navigate('/roster')}>Company</button>
          <button onClick={() => navigate('/pods')}>Pod</button>
          <button className="segment-active">Brand</button>
          <button onClick={() => setSelectedProcessId(null)}>Process</button>
          <button onClick={() => navigate('/employees')}>Employee</button>
        </div>
        <div className="brand-pills" aria-label="Brands">
          {brands.filter((item) => item.active).map((item, index) => (
            <button
              key={item.id}
              className={`brand-pill ${item.id === selectedBrandId ? 'brand-pill-selected' : ''}`}
              onClick={() => {
                setBrandChoice(item.id)
                setSelectedProcessId(null)
              }}
            >
              <span className={`brand-dot brand-color-${index % 5}`} />
              {item.name}
            </button>
          ))}
        </div>
      </section>

      <section className="panel brand-summary">
        <div>
          <div className="brand-title-line">
            <h2>{brand?.name ?? 'Select a brand'}</h2>
            <span className="badge badge-purple">{selectedProcess?.employees.filter((item) => item.primary).length ?? 0} assigned employees</span>
            {brand?.singleResource && <span className="badge badge-amber">Single-resource</span>}
          </div>
          <p>
            {selectedProcess
              ? `${selectedProcess.type} · ${selectedProcess.calendarType.replaceAll('_', ' ').toLowerCase()} · minimum ${selectedProcess.minStaffWeekday} on weekdays`
              : 'No processes are configured for this brand yet.'}
          </p>
        </div>
        <div className="summary-actions">
          {brandProcesses.length > 1 && (
            <select aria-label="Choose process" value={selectedProcess?.id ?? ''} onChange={(event) => setSelectedProcessId(Number(event.target.value))}>
              {brandProcesses.map((process) => <option value={process.id} key={process.id}>{process.type}</option>)}
            </select>
          )}
          <button className="button button-outline" onClick={() => navigate('/brands')}>Edit rules</button>
          <button className="button button-primary" onClick={() => navigate('/brands')}>+ Add override</button>
        </div>
      </section>

      {selectedProcess && (
        <section className="panel coverage-grid-panel">
          <div className="coverage-matrix-scroll">
            <table className="coverage-matrix">
              <thead>
                <tr>
                  <th className="coverage-label">PROCESS · REQUIRED</th>
                  {roster.days.map((date) => (
                    <th key={date}>
                      <span>{new Intl.DateTimeFormat('en', { weekday: 'narrow' }).format(new Date(`${date}T00:00:00`))}</span>
                      <strong>{Number(date.slice(8, 10))}</strong>
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                <tr className="required-row">
                  <td className="coverage-label"><strong>{selectedProcess.type} · Required</strong><small>Minimum staff per day</small></td>
                  {dayRows.map((day) => (
                    <td key={day.date} className={day.required > day.actual ? 'coverage-cell-gap' : day.required ? 'coverage-cell-ok' : 'coverage-cell-closed'}>
                      {day.required ? `${day.actual}/${day.required}` : '—'}
                    </td>
                  ))}
                </tr>
                {selectedProcess.employees.map((assigned) => {
                  const row = roster.rows.find((item) => item.employeeId === assigned.id)
                  return (
                    <tr className="coverage-person-row" key={assigned.id}>
                      <td className="coverage-label"><strong>{assigned.name}</strong><small>{assigned.primary ? selectedProcess.type : 'Backup resource'}</small></td>
                      {roster.days.map((date, index) => {
                        const status = row?.cells[index]?.status ?? 'OFF'
                        const covering = roster.covers.some((cover) => cover.employeeId === assigned.id && cover.processId === selectedProcess.id && cover.date === date)
                        return (
                          <td key={date}>
                            <span className={`coverage-person-cell status-${status.toLowerCase()} ${covering ? 'is-covering' : ''}`} title={`${assigned.name} · ${shortDate(date)} · ${statusLabel(status)}`}>
                              {statusLetter(status)}
                            </span>
                          </td>
                        )
                      })}
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
          <div className="roster-footer">
            <span>{selectedProcess.employees.length} assigned resources · {monthTitle(month)}</span>
            <div className="legend"><span><i className="legend-work" /> Working</span><span><i className="legend-off" /> Weekly off</span><span><i className="legend-cover" /> Cover</span></div>
          </div>
        </section>
      )}
      {!selectedProcess && <div className="panel empty-inline">This brand has no processes configured.</div>}

      {dayRows.some((day) => day.required > day.actual) && (
        <section className="alert alert-error coverage-alert">
          <div><strong>Coverage gap detected for {selectedProcess?.brand} · {selectedProcess?.type}</strong><p>There are days below the required staffing level. Review conflict details and available backup suggestions.</p></div>
          <button className="button button-primary" onClick={() => navigate('/conflicts')}>Suggest fix</button>
        </section>
      )}
    </div>
  )
}

export function ConflictsPage() {
  const { month, roster, validation, setRoster, notify } = useWorkspace()
  const { employees } = useReferenceData()
  const [loadedValidation, setLoadedValidation] = useState<{
    roster: RosterView
    result: ValidationResult
  } | null>(null)
  const [show, setShow] = useState<'MANDATORY' | 'PREFERENCE'>('MANDATORY')
  const [selected, setSelected] = useState<ValidationIssue | null | undefined>(undefined)
  const [busy, setBusy] = useState(false)
  const navigate = useNavigate()

  const result = validation
    ?? (loadedValidation?.roster === roster ? loadedValidation.result : null)

  useEffect(() => {
    let active = true
    if (!roster || validation) return
    validateRoster(roster.rosterId)
      .then((value) => {
        if (!active) return
        setLoadedValidation({ roster, result: value })
        setSelected(value.issues[0] ?? null)
      })
      .catch((error: unknown) => {
        if (active) notify(error instanceof Error ? error.message : 'Could not load validation issues.', 'error')
      })
    return () => {
      active = false
    }
  }, [notify, roster, validation])

  const visibleIssues = useMemo(
    () => (result?.issues ?? []).filter((issue) => issue.severity === show),
    [result, show],
  )

  const selectedIssue = selected === undefined
    ? visibleIssues[0] ?? null
    : selected && visibleIssues.includes(selected)
      ? selected
      : selected === null
        ? null
        : visibleIssues[0] ?? null

  const candidates = (selectedIssue?.backupCandidateIds ?? [])
    .map((id) => employees.find((employee) => employee.id === id))
    .filter((employee): employee is EmployeeView => Boolean(employee?.active))
  const availableCandidates = candidates.filter((employee) => {
    if (!roster || !selectedIssue?.date) return false
    const row = roster.rows.find((item) => item.employeeId === employee.id)
    const dayIndex = roster.days.indexOf(selectedIssue.date)
    return dayIndex >= 0 && row?.cells[dayIndex]?.status === 'WORK'
  })

  const assignCover = async (employee: EmployeeView) => {
    if (!roster || !selectedIssue?.date || !selectedIssue.processId) return
    setBusy(true)
    try {
      const response = await addCover(roster.rosterId, selectedIssue.processId, employee.id, selectedIssue.date)
      setRoster(response.roster)
      const next = await validateRoster(response.roster.rosterId)
      setLoadedValidation({ roster: response.roster, result: next })
      setSelected(next.issues.find((issue) =>
        issue.processId === selectedIssue.processId && issue.date === selectedIssue.date,
      ) ?? next.issues[0] ?? null)
      notify(`Cover assigned to ${employee.name}. Roster validation refreshed.`)
    } catch (error) {
      notify(error instanceof Error ? error.message : 'Could not assign cover.', 'error')
    } finally {
      setBusy(false)
    }
  }

  if (!roster) {
    return <div className="panel empty-panel"><CircleAlert size={32} /><h2>No roster to validate</h2><p>Generate a roster for {monthTitle(month)} to review issues and backup suggestions.</p></div>
  }

  return (
    <div className="conflicts-layout">
      <section className="conflict-main">
        <div className="conflict-change-banner">
          <span className="badge badge-blue">CHANGE</span>
          <span>{result ? `Validation results for ${monthTitle(month)} · ${roster.status.toLowerCase()} roster` : 'Validating roster…'}</span>
          <button className="icon-button" aria-label="Refresh validation" onClick={async () => {
            try {
              const next = await validateRoster(roster.rosterId)
              setLoadedValidation({ roster, result: next })
              setSelected(next.issues[0] ?? null)
              notify('Validation results refreshed.')
            } catch (error) {
              notify(error instanceof Error ? error.message : 'Validation failed.', 'error')
            }
          }}><ChevronDown size={16} /></button>
        </div>
        <div className="conflict-tabs">
          <button className={show === 'MANDATORY' ? 'conflict-tab-active' : ''} onClick={() => { setShow('MANDATORY'); setSelected(undefined) }}>Mandatory ({issueCount(result, 'MANDATORY')})</button>
          <button className={show === 'PREFERENCE' ? 'conflict-tab-active' : ''} onClick={() => { setShow('PREFERENCE'); setSelected(undefined) }}>Preference ({issueCount(result, 'PREFERENCE')})</button>
        </div>
        <div className="issue-list conflict-list">
          {visibleIssues.length ? visibleIssues.map((issue, index) => (
            <IssueCard
              key={`${issue.type}-${issue.date}-${issue.processId}-${index}`}
              issue={issue}
              onClick={() => setSelected(issue)}
            />
          )) : (
            <div className="panel empty-inline success-empty"><Check size={20} /> No {show.toLowerCase()} issues remain.</div>
          )}
        </div>
      </section>

      <aside className="panel suggestions-panel">
        <div className="suggestions-heading">
          <div><h2>Backup suggestions</h2><p>{selectedIssue ? `${selectedIssue.brandName ?? 'Roster'} · ${selectedIssue.processType ?? selectedIssue.type} · ${selectedIssue.date ? shortDate(selectedIssue.date) : ''}` : 'Select an issue to see possible fixes'}</p></div>
          <button className="icon-button" aria-label="Close suggestions" onClick={() => setSelected(null)}><X size={17} /></button>
        </div>
        {selectedIssue ? (
          <>
            <div className="selected-issue-note"><strong>Why this needs attention</strong><p>{selectedIssue.message}</p></div>
            <div className="suggestion-rank-label"><Sparkles size={14} /> RANKED BY IMPACT</div>
            {candidates.length ? candidates.map((employee, index) => {
              const rosterRow = roster.rows.find((row) => row.employeeId === employee.id)
              const dateIndex = selectedIssue.date ? roster.days.indexOf(selectedIssue.date) : -1
              const dayStatus = dateIndex >= 0 ? rosterRow?.cells[dateIndex]?.status : undefined
              const isAvailable = availableCandidates.some((candidate) => candidate.id === employee.id)
              return (
                <article className={`suggestion-card ${isAvailable ? 'suggestion-best' : ''}`} key={employee.id}>
                  <div className="suggestion-person">
                    <div className="person-avatar">{employee.name.split(/\s+/).map((part) => part[0]).slice(0, 2).join('')}</div>
                    <div><strong>{employee.name}</strong><small>{employee.podName ?? 'No pod'} · {employee.assignments.find((assignment) => assignment.processId === selectedIssue.processId)?.primary ? 'Primary resource' : 'Backup resource'}</small></div>
                    <span className={`badge ${isAvailable ? 'badge-green' : 'badge-gray'}`}>{isAvailable ? (index === 0 ? 'BEST MATCH' : 'AVAILABLE') : 'NOT AVAILABLE'}</span>
                  </div>
                  <p className={isAvailable ? 'suggestion-good' : 'suggestion-unavailable'}>
                    {isAvailable ? '✓ Working and eligible on this date' : `× Not scheduled to work${dayStatus ? ` (${statusLabel(dayStatus).toLowerCase()})` : ''}`}
                  </p>
                  <button className={`button ${isAvailable ? 'button-primary' : 'button-outline'}`} disabled={!isAvailable || busy || roster.status === 'PUBLISHED'} onClick={() => void assignCover(employee)}>
                    {busy ? 'Assigning…' : `Assign ${employee.name.split(' ')[0]}`}
                  </button>
                </article>
              )
            }) : (
              <div className="empty-suggestions">No eligible backup suggestions were returned for this issue. Review assignments or staffing rules.</div>
            )}
            <p className="suggestions-footnote">After assigning a cover, validation runs again and the issue list refreshes.</p>
          </>
        ) : (
          <div className="empty-suggestions">Select a conflict to review its details and available backup resources.</div>
        )}
        <button className="text-link suggestions-open-roster" onClick={() => navigate('/roster')}>Open roster <ArrowRight size={14} /></button>
      </aside>
    </div>
  )
}
