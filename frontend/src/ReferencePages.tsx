import { useEffect, useMemo, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { Plus, Search, Trash2, UserRound } from 'lucide-react'
import {
  calendarTypes,
  createAssignment,
  createBrand,
  createEmployee,
  createHoliday,
  createLeave,
  createOverride,
  createPod,
  createProcess,
  deactivateBrand,
  deactivateEmployee,
  deleteAssignment,
  deleteHoliday,
  deleteOverride,
  deletePod,
  deleteProcess,
  getBrands,
  getEmployees,
  getHolidays,
  getLeaves,
  getOverrides,
  getPods,
  getProcesses,
  leaveTypes,
  processTypes,
  updateBrand,
  updateEmployee,
  updateHoliday,
  updateLeave,
  updatePod,
  updateProcess,
} from './api'
import { useWorkspace } from './workspace'
import { shortDate } from './domain'
import type {
  AssignmentView,
  CalendarType,
  CoverageOverrideView,
  EmployeeView,
  HolidayView,
  LeaveType,
  LeaveView,
  PodView,
  ProcessType,
  ProcessView,
} from './types'

function useReloadingData<T>(loader: () => Promise<T>, dependencies: unknown[] = []) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)
  const reload = () => setReloadKey((key) => key + 1)

  useEffect(() => {
    let active = true
    loader()
      .then((result) => {
        if (active) {
          setData(result)
          setError('')
        }
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : 'Could not load data.')
      })
    return () => {
      active = false
    }
    // The dependency list is supplied by the page so related filters can trigger a refresh.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [reloadKey, ...dependencies])

  return { data, error, reload }
}

function PanelTitle({ title, detail, action }: { title: string; detail?: string; action?: ReactNode }) {
  return (
    <div className="panel-heading">
      <div><h2>{title}</h2>{detail && <p>{detail}</p>}</div>
      {action}
    </div>
  )
}

function LoadingPanel({ error }: { error: string }) {
  return (
    <div className="panel empty-inline">
      {error ? <><span className="status-dot dot-red" />{error}</> : <span className="muted">Loading…</span>}
    </div>
  )
}

function saveFailure(notify: (message: string, kind?: 'success' | 'error' | 'info') => void, error: unknown) {
  notify(error instanceof Error ? error.message : 'The change could not be saved.', 'error')
}

export function EmployeesPage() {
  const { notify } = useWorkspace()
  const { data: employees, error, reload } = useReloadingData(getEmployees)
  const { data: pods } = useReloadingData(getPods)
  const { data: processes } = useReloadingData(getProcesses)
  const [search, setSearch] = useState('')
  const [editing, setEditing] = useState<EmployeeView | null>(null)
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [podId, setPodId] = useState('')
  const [weeklyOff, setWeeklyOff] = useState('')
  const [saving, setSaving] = useState(false)

  const startCreate = () => {
    setEditing(null)
    setName('')
    setEmail('')
    setPodId('')
    setWeeklyOff('')
  }

  const startEdit = (employee: EmployeeView) => {
    setEditing(employee)
    setName(employee.name)
    setEmail(employee.email ?? '')
    setPodId(employee.podId ? String(employee.podId) : '')
    setWeeklyOff(employee.preferredWeeklyOff ?? '')
  }

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      const request = {
        name: name.trim(),
        email: email.trim() || null,
        podId: podId ? Number(podId) : null,
        preferredWeeklyOff: weeklyOff || null,
        active: editing?.active ?? true,
      }
      if (editing) await updateEmployee(editing.id, request)
      else await createEmployee(request)
      notify(editing ? 'Employee updated.' : 'Employee created.')
      startCreate()
      reload()
    } catch (reason) {
      saveFailure(notify, reason)
    } finally {
      setSaving(false)
    }
  }

  const deactivate = async (employee: EmployeeView) => {
    if (!window.confirm(`Deactivate ${employee.name}? They will no longer be included in new rosters.`)) return
    try {
      await deactivateEmployee(employee.id)
      notify(`${employee.name} deactivated.`)
      reload()
      if (editing?.id === employee.id) startCreate()
    } catch (reason) {
      saveFailure(notify, reason)
    }
  }

  const filtered = (employees ?? []).filter((employee) =>
    `${employee.name} ${employee.podName ?? ''} ${employee.assignments.map((item) => item.brand).join(' ')}`
      .toLowerCase().includes(search.toLowerCase()),
  )
  const processName = (id: number) => processes?.find((process) => process.id === id)

  return (
    <div className="reference-layout">
      <section className="panel reference-list-panel">
        <PanelTitle title="Employees" detail={`${employees?.length ?? 0} employees · manage active status and assignments`} action={
          <button className="button button-primary" onClick={startCreate}><Plus size={15} /> Add employee</button>
        } />
        <label className="search-field"><Search size={16} /><input placeholder="Search employees" value={search} onChange={(event) => setSearch(event.target.value)} /></label>
        {error ? <LoadingPanel error={error} /> : !employees ? <LoadingPanel error="" /> : (
          <div className="data-table-wrap">
            <table className="data-table">
              <thead><tr><th>EMPLOYEE</th><th>POD</th><th>ASSIGNMENTS</th><th>STATUS</th><th /></tr></thead>
              <tbody>
                {filtered.map((employee) => (
                  <tr key={employee.id} className={editing?.id === employee.id ? 'row-selected' : ''}>
                    <td><div className="table-person"><div className="person-avatar">{employee.name.split(/\s+/).map((part) => part[0]).slice(0, 2).join('')}</div><div><strong>{employee.name}</strong><small>{employee.preferredWeeklyOff ? `Prefers ${employee.preferredWeeklyOff.toLowerCase()} off` : 'No preferred off day'}</small></div></div></td>
                    <td>{employee.podName ?? <span className="muted">Unassigned</span>}</td>
                    <td>{employee.assignments.length ? employee.assignments.map((assignment) => `${assignment.brand} · ${assignment.processType}`).join(', ') : <span className="muted">No process</span>}</td>
                    <td><span className={`badge ${employee.active ? 'badge-green' : 'badge-gray'}`}>{employee.active ? 'ACTIVE' : 'INACTIVE'}</span></td>
                    <td><button className="button button-small button-outline" onClick={() => startEdit(employee)}>Edit</button></td>
                  </tr>
                ))}
                {!filtered.length && <tr><td className="table-empty" colSpan={5}>No employees match your search.</td></tr>}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <aside className="panel editor-panel">
        <PanelTitle title={editing ? 'Edit employee' : 'Add employee'} detail={editing ? editing.name : 'Add a person to the roster team'} />
        <form className="form-stack" onSubmit={(event) => void submit(event)}>
          <label>Name<input required maxLength={120} value={name} onChange={(event) => setName(event.target.value)} placeholder="Employee name" /></label>
          <label>Email<input type="email" maxLength={150} value={email} onChange={(event) => setEmail(event.target.value)} placeholder="name@example.com" /></label>
          <label>Pod<select value={podId} onChange={(event) => setPodId(event.target.value)}><option value="">No pod</option>{(pods ?? []).map((pod) => <option value={pod.id} key={pod.id}>{pod.name}</option>)}</select></label>
          <label>Preferred weekly off<select value={weeklyOff} onChange={(event) => setWeeklyOff(event.target.value)}><option value="">No preference</option>{['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'].map((day) => <option value={day} key={day}>{day[0] + day.slice(1).toLowerCase()}</option>)}</select></label>
          <div className="form-actions"><button className="button button-primary" type="submit" disabled={saving}>{saving ? 'Saving…' : editing ? 'Save changes' : 'Create employee'}</button>{editing && <button className="button button-outline" type="button" onClick={() => void deactivate(editing)}>Deactivate</button>}</div>
        </form>
        {editing && <div className="form-hint">Assignments: {editing.assignments.map((item) => `${processName(item.processId)?.brand ?? item.brand} · ${item.processType}`).join(', ') || 'none'}</div>}
      </aside>
    </div>
  )
}

type CatalogTab = 'Brands & Processes' | 'Assignments' | 'Overrides'

export function BrandProcessPage() {
  const { month, notify } = useWorkspace()
  const { data: brands, reload: reloadBrands } = useReloadingData(getBrands)
  const { data: processes, reload: reloadProcesses } = useReloadingData(getProcesses)
  const { data: employees, reload: reloadEmployees } = useReloadingData(getEmployees)
  const { data: overrides, reload: reloadOverrides } = useReloadingData(getOverrides)
  const [tab, setTab] = useState<CatalogTab>('Brands & Processes')
  const [brandId, setBrandId] = useState('')
  const [brandName, setBrandName] = useState('')
  const [brandFormOpen, setBrandFormOpen] = useState(false)
  const [processId, setProcessId] = useState<number | null>(null)
  const [processBrand, setProcessBrand] = useState('')
  const [processType, setProcessType] = useState<ProcessType>('CS')
  const [calendar, setCalendar] = useState<CalendarType>('EXCEPT_HOLIDAYS')
  const [weekday, setWeekday] = useState(1)
  const [sunday, setSunday] = useState(1)
  const [holiday, setHoliday] = useState(0)
  const [employeeId, setEmployeeId] = useState('')
  const [assignmentProcessId, setAssignmentProcessId] = useState('')
  const [primary, setPrimary] = useState(true)
  const [overrideProcessId, setOverrideProcessId] = useState('')
  const [overrideDate, setOverrideDate] = useState('')
  const [overrideDateMonth, setOverrideDateMonth] = useState(month)
  const [overrideMin, setOverrideMin] = useState(2)
  const [overrideReason, setOverrideReason] = useState('')
  const [saving, setSaving] = useState(false)

  const defaultBrand = brands?.find((brand) => brand.active) ?? brands?.[0]
  const selectedBrand = brands?.find((brand) => String(brand.id) === brandId)
    ?? (!brandFormOpen ? defaultBrand : undefined)
  const brandProcesses = processes?.filter((process) => process.brandId === selectedBrand?.id) ?? []
  const currentOverrideDate = overrideDateMonth === month ? overrideDate : `${month}-01`
  const allAssignments: { assignment: AssignmentView; employee: EmployeeView }[] = (employees ?? []).flatMap((employee) =>
    employee.assignments.map((assignment) => ({ assignment, employee })),
  )

  const resetProcess = () => {
    setProcessId(null)
    setBrandFormOpen(false)
    setProcessType('CS')
    setCalendar('EXCEPT_HOLIDAYS')
    setWeekday(1)
    setSunday(1)
    setHoliday(0)
  }

  const editProcess = (process: ProcessView) => {
    setBrandFormOpen(false)
    setProcessId(process.id)
    setProcessBrand(String(process.brandId))
    setProcessType(process.type)
    setCalendar(process.calendarType)
    setWeekday(process.minStaffWeekday)
    setSunday(process.minStaffSunday)
    setHoliday(process.minStaffHoliday)
  }

  const refreshCatalog = () => {
    reloadBrands()
    reloadProcesses()
    reloadEmployees()
    reloadOverrides()
  }

  const saveBrand = async (event: FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      const name = brandName.trim()
      const saved = selectedBrand
        ? await updateBrand(selectedBrand.id, { name, active: selectedBrand.active })
        : await createBrand({ name, active: true })
      setBrandId(String(saved.id))
      setBrandName(saved.name)
      notify(selectedBrand ? 'Brand updated.' : 'Brand created.')
      reloadBrands()
    } catch (reason) {
      saveFailure(notify, reason)
    } finally {
      setSaving(false)
    }
  }

  const saveProcess = async (event: FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      const body = {
        brandId: Number(processBrand || selectedBrand?.id || 0),
        type: processType,
        calendarType: calendar,
        minStaffWeekday: weekday,
        minStaffSunday: sunday,
        minStaffHoliday: holiday,
      }
      if (processId) await updateProcess(processId, body)
      else await createProcess(body)
      notify(processId ? 'Process rules updated.' : 'Process created.')
      resetProcess()
      refreshCatalog()
    } catch (reason) {
      saveFailure(notify, reason)
    } finally {
      setSaving(false)
    }
  }

  const saveAssignment = async (event: FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      await createAssignment({ employeeId: Number(employeeId), processId: Number(assignmentProcessId), primary })
      notify('Employee assignment created.')
      setEmployeeId('')
      refreshCatalog()
    } catch (reason) {
      saveFailure(notify, reason)
    } finally {
      setSaving(false)
    }
  }

  const saveOverride = async (event: FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      await createOverride({
        processId: Number(overrideProcessId),
        date: currentOverrideDate,
        minStaff: overrideMin,
        reason: overrideReason.trim() || null,
      })
      notify('Coverage override created.')
      reloadOverrides()
    } catch (reason) {
      saveFailure(notify, reason)
    } finally {
      setSaving(false)
    }
  }

  const removeAssignment = async (assignment: AssignmentView) => {
    try {
      await deleteAssignment(assignment.assignmentId)
      notify('Assignment removed.')
      refreshCatalog()
    } catch (reason) {
      saveFailure(notify, reason)
    }
  }

  const removeProcess = async (process: ProcessView) => {
    if (!window.confirm(`Delete ${process.brand} · ${process.type}?`)) return
    try {
      await deleteProcess(process.id)
      notify('Process deleted.')
      resetProcess()
      refreshCatalog()
    } catch (reason) {
      saveFailure(notify, reason)
    }
  }

  const removeOverride = async (override: CoverageOverrideView) => {
    try {
      await deleteOverride(override.id)
      notify('Coverage override deleted.')
      reloadOverrides()
    } catch (reason) {
      saveFailure(notify, reason)
    }
  }

  return (
    <div className="page-stack">
      <div className="reference-toolbar">
        <div className="segmented-control">
          {(['Brands & Processes', 'Assignments', 'Overrides'] as CatalogTab[]).map((option) => (
            <button key={option} className={tab === option ? 'segment-active' : ''} onClick={() => setTab(option)}>{option}</button>
          ))}
        </div>
        {tab === 'Brands & Processes' && (
          <div className="toolbar-actions">
            <button className="button button-outline" onClick={() => {
              setBrandId('')
              setBrandName('')
              setProcessId(null)
              setBrandFormOpen(true)
            }}><Plus size={15} /> Add brand</button>
            {selectedBrand && <button className="button button-outline" onClick={() => {
              setBrandName(selectedBrand.name)
              setBrandFormOpen(true)
              setProcessId(null)
            }}>Edit brand</button>}
            <button className="button button-primary" onClick={() => {
              resetProcess()
              setProcessBrand(String(selectedBrand?.id ?? ''))
            }}><Plus size={15} /> Add process</button>
          </div>
        )}
      </div>

      {tab === 'Brands & Processes' && (
        <div className="reference-layout catalog-layout">
          <section className="panel reference-list-panel">
            <div className="brand-selector-row">
              <div className="brand-pills">
                {(brands ?? []).map((brand) => (
                  <button className={`brand-pill ${brand.id === selectedBrand?.id ? 'brand-pill-selected' : ''}`} key={brand.id} onClick={() => {
                    setBrandId(String(brand.id))
                    setBrandName(brand.name)
                    setProcessBrand(String(brand.id))
                    setBrandFormOpen(false)
                    setProcessId(null)
                  }}>
                    <span className="brand-dot brand-color-2" />{brand.name}
                  </button>
                ))}
              </div>
            </div>
            <div className="data-table-wrap">
              <table className="data-table process-table">
                <thead><tr><th>BRAND</th><th>PROCESS</th><th>CALENDAR</th><th>MIN WEEKDAY</th><th>MIN SUN</th><th>ASSIGNED</th><th /></tr></thead>
                <tbody>
                  {brandProcesses.map((process) => (
                    <tr key={process.id} className={process.id === processId ? 'row-selected' : ''}>
                      <td><strong>{process.brand}</strong></td>
                      <td>{process.type}</td>
                      <td><span className="badge badge-purple">{process.calendarType.replaceAll('_', ' ')}</span></td>
                      <td>{process.minStaffWeekday}</td>
                      <td>{process.minStaffSunday}</td>
                      <td>{process.employees.map((employee) => employee.name.split(' ')[0]).join(', ') || '—'}</td>
                      <td><button className="text-link" onClick={() => editProcess(process)}>Edit</button></td>
                    </tr>
                  ))}
                  {!brandProcesses.length && <tr><td colSpan={7} className="table-empty">No processes for this brand.</td></tr>}
                </tbody>
              </table>
            </div>
            {selectedBrand && <div className="form-hint">Brand summary: {selectedBrand.processes.length} process(es), {selectedBrand.singleResource ? 'single-resource' : 'multi-resource'}.</div>}
          </section>
          <aside className="panel editor-panel">
            <PanelTitle title={processId ? 'Edit process' : brandFormOpen ? (selectedBrand ? 'Edit brand' : 'Create brand') : 'Add process'} detail={processId ? selectedBrand?.name : 'Manage operating setup'} />
            {!brandFormOpen ? (
              <form className="form-stack" onSubmit={(event) => void saveProcess(event)}>
                <label>Brand<select required value={processBrand || String(selectedBrand?.id ?? '')} onChange={(event) => setProcessBrand(event.target.value)}>{(brands ?? []).filter((item) => item.active).map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
                <label>Process type<select value={processType} onChange={(event) => setProcessType(event.target.value as ProcessType)}>{processTypes.map((type) => <option value={type} key={type}>{type}</option>)}</select></label>
                <label>Operating calendar<select value={calendar} onChange={(event) => setCalendar(event.target.value as CalendarType)}>{calendarTypes.map((item) => <option value={item.value} key={item.value}>{item.label}</option>)}</select></label>
                <div className="number-fields">
                  <label>Minimum weekday<input type="number" min="0" value={weekday} onChange={(event) => setWeekday(Number(event.target.value))} /></label>
                  <label>Minimum Sunday<input type="number" min="0" value={sunday} onChange={(event) => setSunday(Number(event.target.value))} /></label>
                </div>
                <label>Minimum holiday<input type="number" min="0" value={holiday} onChange={(event) => setHoliday(Number(event.target.value))} /></label>
                <div className="form-actions">
                  <button className="button button-primary" type="submit" disabled={saving}>{saving ? 'Saving…' : processId ? 'Save rules' : 'Create process'}</button>
                  {processId && <button type="button" className="button button-outline" onClick={() => {
                    const item = processes?.find((process) => process.id === processId)
                    if (item) void removeProcess(item)
                  }}>Delete process</button>}
                </div>
              </form>
            ) : (
              <form className="form-stack" onSubmit={(event) => void saveBrand(event)}>
                <label>Brand name<input required maxLength={120} value={brandName} onChange={(event) => setBrandName(event.target.value)} /></label>
                <div className="form-actions"><button className="button button-primary" type="submit" disabled={saving}>{saving ? 'Saving…' : selectedBrand ? 'Save brand' : 'Create brand'}</button>{selectedBrand && <button type="button" className="button button-outline" onClick={async () => {
                  try {
                    const result = await deactivateBrand(selectedBrand.id)
                    notify(`${result.name} deactivated.`)
                    reloadBrands()
                  } catch (reason) {
                    saveFailure(notify, reason)
                  }
                }}>Deactivate</button>}</div>
                <button className="text-link" type="button" onClick={() => { resetProcess(); setProcessBrand(String(selectedBrand?.id ?? '')) }}>Add a process to this brand <span>→</span></button>
              </form>
            )}
          </aside>
        </div>
      )}

      {tab === 'Assignments' && (
        <div className="reference-layout">
          <section className="panel reference-list-panel">
            <PanelTitle title="Employee assignments" detail="Primary and backup process assignments" />
            <div className="data-table-wrap"><table className="data-table">
              <thead><tr><th>EMPLOYEE</th><th>BRAND · PROCESS</th><th>ROLE</th><th /></tr></thead>
              <tbody>{allAssignments.map(({ assignment, employee }) => (
                <tr key={assignment.assignmentId}><td>{employee.name}</td><td>{assignment.brand} · {assignment.processType}</td><td><span className={`badge ${assignment.primary ? 'badge-purple' : 'badge-gray'}`}>{assignment.primary ? 'PRIMARY' : 'BACKUP'}</span></td><td><button className="icon-button danger-icon" aria-label={`Remove ${employee.name} assignment`} onClick={() => void removeAssignment(assignment)}><Trash2 size={16} /></button></td></tr>
              ))}{!allAssignments.length && <tr><td className="table-empty" colSpan={4}>No assignments yet.</td></tr>}</tbody>
            </table></div>
          </section>
          <aside className="panel editor-panel"><PanelTitle title="Add assignment" detail="Assign an active employee to a process" />
            <form className="form-stack" onSubmit={(event) => void saveAssignment(event)}>
              <label>Employee<select required value={employeeId} onChange={(event) => setEmployeeId(event.target.value)}><option value="">Select employee</option>{(employees ?? []).filter((employee) => employee.active).map((employee) => <option value={employee.id} key={employee.id}>{employee.name}</option>)}</select></label>
              <label>Process<select required value={assignmentProcessId} onChange={(event) => setAssignmentProcessId(event.target.value)}><option value="">Select process</option>{(processes ?? []).map((process) => <option value={process.id} key={process.id}>{process.brand} · {process.type}</option>)}</select></label>
              <label className="checkbox-line"><input type="checkbox" checked={primary} onChange={(event) => setPrimary(event.target.checked)} /> Primary resource</label>
              <button className="button button-primary" type="submit" disabled={saving}>{saving ? 'Saving…' : 'Create assignment'}</button>
            </form>
          </aside>
        </div>
      )}

      {tab === 'Overrides' && (
        <div className="reference-layout">
          <section className="panel reference-list-panel">
            <PanelTitle title="Coverage overrides" detail="Special staffing rules for specific dates" />
            <div className="data-table-wrap"><table className="data-table">
              <thead><tr><th>DATE</th><th>BRAND · PROCESS</th><th>MIN STAFF</th><th>REASON</th><th /></tr></thead>
              <tbody>{(overrides ?? []).map((override) => (
                <tr key={override.id}><td>{shortDate(override.date)}</td><td>{override.brand} · {override.processType}</td><td>{override.minStaff}</td><td>{override.reason ?? '—'}</td><td><button className="icon-button danger-icon" aria-label="Delete override" onClick={() => void removeOverride(override)}><Trash2 size={16} /></button></td></tr>
              ))}{!overrides?.length && <tr><td className="table-empty" colSpan={5}>No coverage overrides set.</td></tr>}</tbody>
            </table></div>
          </section>
          <aside className="panel editor-panel"><PanelTitle title="Add override" detail="The date-specific value takes priority over calendar rules" />
            <form className="form-stack" onSubmit={(event) => void saveOverride(event)}>
              <label>Process<select required value={overrideProcessId} onChange={(event) => setOverrideProcessId(event.target.value)}><option value="">Select process</option>{(processes ?? []).map((process) => <option value={process.id} key={process.id}>{process.brand} · {process.type}</option>)}</select></label>
              <label>Date<input required type="date" value={currentOverrideDate} onChange={(event) => {
                setOverrideDate(event.target.value)
                setOverrideDateMonth(month)
              }} /></label>
              <label>Minimum staff<input type="number" min="0" required value={overrideMin} onChange={(event) => setOverrideMin(Number(event.target.value))} /></label>
              <label>Reason<input maxLength={255} value={overrideReason} onChange={(event) => setOverrideReason(event.target.value)} placeholder="e.g. Sale day" /></label>
              <button className="button button-primary" type="submit" disabled={saving}>{saving ? 'Saving…' : 'Add override'}</button>
            </form>
          </aside>
        </div>
      )}
    </div>
  )
}

export function PodsPage() {
  const { notify } = useWorkspace()
  const { data: pods, error, reload } = useReloadingData(getPods)
  const { data: employees } = useReloadingData(getEmployees)
  const [editing, setEditing] = useState<PodView | null>(null)
  const [name, setName] = useState('')
  const [leadId, setLeadId] = useState('')
  const [saving, setSaving] = useState(false)

  const selectPod = (pod: PodView) => {
    setEditing(pod)
    setName(pod.name)
    setLeadId(pod.leadId ? String(pod.leadId) : '')
  }
  const reset = () => {
    setEditing(null)
    setName('')
    setLeadId('')
  }
  const save = async (event: FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      const body = { name: name.trim(), leadId: leadId ? Number(leadId) : null }
      if (editing) await updatePod(editing.id, body)
      else await createPod(body)
      notify(editing ? 'Pod updated.' : 'Pod created.')
      reset()
      reload()
    } catch (reason) {
      saveFailure(notify, reason)
    } finally {
      setSaving(false)
    }
  }
  const remove = async (pod: PodView) => {
    if (!window.confirm(`Delete ${pod.name}?`)) return
    try {
      await deletePod(pod.id)
      notify('Pod deleted.')
      reset()
      reload()
    } catch (reason) {
      saveFailure(notify, reason)
    }
  }

  return (
    <div className="reference-layout">
      <section className="panel reference-list-panel">
        <PanelTitle title="Pods" detail="Each pod can have one employee lead" action={<button className="button button-primary" onClick={reset}><Plus size={15} /> Add pod</button>} />
        {error ? <LoadingPanel error={error} /> : !pods ? <LoadingPanel error="" /> : (
          <div className="pod-grid">{pods.map((pod, index) => {
            const podEmployees = (employees ?? []).filter((employee) => employee.podId === pod.id)
            return <article className={`pod-card ${editing?.id === pod.id ? 'pod-card-selected' : ''}`} key={pod.id}>
              <div className="pod-card-head"><span className={`pod-symbol pod-symbol-${index % 5}`}>{pod.name.slice(-1)}</span><button className="text-link" onClick={() => selectPod(pod)}>Edit</button></div>
              <h3>{pod.name}</h3><p>{pod.employeeCount} employees{pod.leadName ? ` · Lead: ${pod.leadName}` : ' · No lead assigned'}</p>
              <div className="avatar-stack">{podEmployees.slice(0, 5).map((employee) => <span className="mini-avatar" title={employee.name} key={employee.id}>{employee.name.split(/\s+/).map((part) => part[0]).slice(0, 2).join('')}</span>)}{pod.employeeCount > 5 && <span className="mini-avatar mini-more">+{pod.employeeCount - 5}</span>}</div>
              <button className="button button-outline button-small" disabled={pod.employeeCount > 0} onClick={() => void remove(pod)}>Delete pod</button>
            </article>
          })}</div>
        )}
      </section>
      <aside className="panel editor-panel"><PanelTitle title={editing ? 'Edit pod' : 'Create pod'} detail={editing?.name ?? 'Create a team grouping'} />
        <form className="form-stack" onSubmit={(event) => void save(event)}>
          <label>Pod name<input required maxLength={100} value={name} onChange={(event) => setName(event.target.value)} /></label>
          <label>Pod lead<select value={leadId} onChange={(event) => setLeadId(event.target.value)}><option value="">No lead</option>{(employees ?? []).filter((employee) => employee.active && (!editing || employee.podId === editing.id)).map((employee) => <option value={employee.id} key={employee.id}>{employee.name}</option>)}</select></label>
          <div className="form-actions"><button className="button button-primary" type="submit" disabled={saving}>{saving ? 'Saving…' : editing ? 'Save pod' : 'Create pod'}</button>{editing && <button className="button button-outline" type="button" onClick={() => void remove(editing)} disabled={editing.employeeCount > 0}>Delete</button>}</div>
          {editing?.employeeCount ? <p className="form-hint">Move employees to another pod before deleting this one.</p> : null}
        </form>
      </aside>
    </div>
  )
}

export function HolidaysPage() {
  const { month, notify } = useWorkspace()
  const { data: holidays, error, reload } = useReloadingData(getHolidays)
  const { data: overrides } = useReloadingData(getOverrides)
  const [editing, setEditing] = useState<HolidayView | null>(null)
  const [date, setDate] = useState(`${month}-01`)
  const [name, setName] = useState('')
  const [saving, setSaving] = useState(false)

  const save = async (event: FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      if (editing) await updateHoliday(editing.id, { date, name: name.trim() })
      else await createHoliday({ date, name: name.trim() })
      notify(editing ? 'Holiday updated.' : 'Holiday created.')
      setEditing(null)
      setName('')
      setDate(`${month}-01`)
      reload()
    } catch (reason) {
      saveFailure(notify, reason)
    } finally {
      setSaving(false)
    }
  }
  const edit = (holiday: HolidayView) => {
    setEditing(holiday)
    setDate(holiday.date)
    setName(holiday.name)
  }
  const remove = async (holiday: HolidayView) => {
    try {
      await deleteHoliday(holiday.id)
      notify('Holiday deleted.')
      reload()
      if (editing?.id === holiday.id) {
        setEditing(null)
        setName('')
      }
    } catch (reason) {
      saveFailure(notify, reason)
    }
  }

  return (
    <div className="reference-layout">
      <section className="panel reference-list-panel">
        <PanelTitle title="Holidays" detail="Public holidays affect process calendars unless overridden" />
        {error ? <LoadingPanel error={error} /> : !holidays ? <LoadingPanel error="" /> : (
          <div className="data-table-wrap"><table className="data-table">
            <thead><tr><th>DATE</th><th>HOLIDAY</th><th>IMPACTED OVERRIDES</th><th /></tr></thead>
            <tbody>{holidays.map((holiday) => (
              <tr key={holiday.id} className={editing?.id === holiday.id ? 'row-selected' : ''}>
                <td>{shortDate(holiday.date)}</td><td><strong>{holiday.name}</strong></td>
                <td>{(overrides ?? []).filter((override) => override.date === holiday.date).length}</td>
                <td className="row-actions"><button className="text-link" onClick={() => edit(holiday)}>Edit</button><button className="icon-button danger-icon" aria-label={`Delete ${holiday.name}`} onClick={() => void remove(holiday)}><Trash2 size={15} /></button></td>
              </tr>
            ))}{!holidays.length && <tr><td colSpan={4} className="table-empty">No holidays configured.</td></tr>}</tbody>
          </table></div>
        )}
      </section>
      <aside className="panel editor-panel"><PanelTitle title={editing ? 'Edit holiday' : 'Add holiday'} detail="Use ISO date format via the date picker" />
        <form className="form-stack" onSubmit={(event) => void save(event)}>
          <label>Date<input type="date" required value={date} onChange={(event) => setDate(event.target.value)} /></label>
          <label>Name<input required maxLength={120} value={name} onChange={(event) => setName(event.target.value)} placeholder="Holiday name" /></label>
          <div className="form-actions"><button className="button button-primary" type="submit" disabled={saving}>{saving ? 'Saving…' : editing ? 'Save holiday' : 'Create holiday'}</button>{editing && <button className="button button-outline" type="button" onClick={() => { setEditing(null); setName('') }}>Cancel</button>}</div>
        </form>
      </aside>
    </div>
  )
}

export function LeavesPage() {
  const { month, notify } = useWorkspace()
  const { data: leaves, error, reload } = useReloadingData(getLeaves)
  const { data: employees } = useReloadingData(getEmployees)
  const [editing, setEditing] = useState<LeaveView | null>(null)
  const [employeeId, setEmployeeId] = useState('')
  const [startDate, setStartDate] = useState(`${month}-01`)
  const [endDate, setEndDate] = useState(`${month}-01`)
  const [type, setType] = useState<LeaveType>('LEAVE')
  const [reason, setReason] = useState('')
  const [impact, setImpact] = useState<Awaited<ReturnType<typeof createLeave>> | null>(null)
  const [saving, setSaving] = useState(false)
  const activeEmployees = useMemo(() => (employees ?? []).filter((employee) => employee.active), [employees])

  const reset = () => {
    setEditing(null)
    setEmployeeId('')
    setStartDate(`${month}-01`)
    setEndDate(`${month}-01`)
    setType('LEAVE')
    setReason('')
  }

  const save = async (event: FormEvent) => {
    event.preventDefault()
    setSaving(true)
    try {
      const request = {
        employeeId: Number(employeeId),
        startDate,
        endDate,
        type,
        reason: reason.trim() || null,
      }
      const result = editing ? await updateLeave(editing.id, request) : await createLeave(request)
      setImpact(result)
      notify(editing ? 'Leave updated and roster impact recalculated.' : 'Leave created and roster impact calculated.')
      reset()
      reload()
    } catch (reasonValue) {
      saveFailure(notify, reasonValue)
    } finally {
      setSaving(false)
    }
  }

  const edit = (leave: LeaveView) => {
    setEditing(leave)
    setEmployeeId(String(leave.employeeId))
    setStartDate(leave.startDate)
    setEndDate(leave.endDate)
    setType(leave.type)
    setReason(leave.reason ?? '')
    setImpact(null)
  }

  return (
    <div className="page-stack">
      <div className="reference-layout">
        <section className="panel reference-list-panel">
          <PanelTitle title="Leave management" detail="Create or update leave and review affected roster months" />
          {error ? <LoadingPanel error={error} /> : !leaves ? <LoadingPanel error="" /> : (
            <div className="data-table-wrap"><table className="data-table">
              <thead><tr><th>EMPLOYEE</th><th>DATES</th><th>TYPE</th><th>REASON</th><th /></tr></thead>
              <tbody>{leaves.map((leave) => (
                <tr className={editing?.id === leave.id ? 'row-selected' : ''} key={leave.id}>
                  <td><strong>{leave.employeeName}</strong></td>
                  <td>{shortDate(leave.startDate)}{leave.endDate !== leave.startDate ? ` – ${shortDate(leave.endDate)}` : ''}</td>
                  <td><span className={`badge ${leave.type === 'LEAVE' ? 'badge-blue' : 'badge-purple'}`}>{leave.type.replace('_', ' ')}</span></td>
                  <td>{leave.reason || '—'}</td>
                  <td><button className="text-link" onClick={() => edit(leave)}>Edit</button></td>
                </tr>
              ))}{!leaves.length && <tr><td className="table-empty" colSpan={5}>No leave records yet.</td></tr>}</tbody>
            </table></div>
          )}
        </section>
        <aside className="panel editor-panel"><PanelTitle title={editing ? 'Update leave' : 'Create leave'} detail="Overlapping leave for an employee is not allowed" />
          <form className="form-stack" onSubmit={(event) => void save(event)}>
            <label>Employee<select required value={employeeId} onChange={(event) => setEmployeeId(event.target.value)}><option value="">Select employee</option>{activeEmployees.map((employee) => <option value={employee.id} key={employee.id}>{employee.name}</option>)}</select></label>
            <div className="number-fields"><label>Start date<input type="date" required value={startDate} onChange={(event) => setStartDate(event.target.value)} /></label><label>End date<input type="date" required min={startDate} value={endDate} onChange={(event) => setEndDate(event.target.value)} /></label></div>
            <label>Type<select value={type} onChange={(event) => setType(event.target.value as LeaveType)}>{leaveTypes.map((item) => <option value={item.value} key={item.value}>{item.label}</option>)}</select></label>
            <label>Reason<textarea maxLength={255} rows={3} value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Optional details" /></label>
            <div className="form-actions"><button className="button button-primary" type="submit" disabled={saving}>{saving ? 'Saving…' : editing ? 'Update leave' : 'Create leave'}</button>{editing && <button className="button button-outline" type="button" onClick={reset}>Cancel</button>}</div>
          </form>
        </aside>
      </div>
      {impact && (
        <section className="panel impact-panel">
          <PanelTitle title="Roster impact" detail={`${impact.employeeName} · ${shortDate(impact.startDate)} to ${shortDate(impact.endDate)}`} />
          {impact.impacts.length ? <div className="impact-months">{impact.impacts.map((item) => (
            <article className="impact-month" key={`${item.year}-${item.month}`}><span className={`badge ${item.newGaps.length ? 'badge-red' : 'badge-green'}`}>{item.result.replaceAll('_', ' ')}</span><strong>{new Intl.DateTimeFormat('en', { month: 'long', year: 'numeric' }).format(new Date(item.year, item.month - 1, 1))}</strong><span>{item.newGaps.length} new coverage gaps · {item.validation.issues.length} total issues</span></article>
          ))}</div> : <div className="empty-inline"><UserRound size={17} /> No saved rosters overlap these dates; leave was saved without roster changes.</div>}
          <p className="form-hint">Leave impact is reported by the API; existing rosters are not automatically regenerated.</p>
        </section>
      )}
    </div>
  )
}
