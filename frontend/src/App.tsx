import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  AlertTriangle,
  Boxes,
  CalendarDays,
  CalendarRange,
  ChartNoAxesCombined,
  ChevronDown,
  CircleHelp,
  ClipboardList,
  Factory,
  LayoutDashboard,
  Menu,
  Users,
  X,
} from 'lucide-react'
import {
  BrowserRouter,
  NavLink,
  Outlet,
  Route,
  Routes,
  useLocation,
  useNavigate,
} from 'react-router-dom'
import { ApiError, generateRoster, getRoster, publishRoster, validateRoster } from './api'
import { issueCount, monthTitle } from './domain'
import { BrandProcessPage, EmployeesPage, HolidaysPage, LeavesPage, PodsPage } from './ReferencePages'
import { BrandCoveragePage, ConflictsPage, DashboardPage, RosterPage } from './RosterPages'
import type { RosterView, ValidationResult } from './types'
import type { WorkspaceContext } from './workspace'
import './App.css'

interface ToastMessage {
  id: number
  message: string
  kind: 'success' | 'error' | 'info'
}

const navigation = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/roster', label: 'Roster', icon: CalendarRange },
  { to: '/coverage', label: 'Brand Coverage', icon: ChartNoAxesCombined },
  { to: '/conflicts', label: 'Conflicts', icon: AlertTriangle },
  { to: '/employees', label: 'Employees', icon: Users },
  { to: '/brands', label: 'Brands & Processes', icon: Factory },
  { to: '/pods', label: 'Pods', icon: Boxes },
  { to: '/holidays', label: 'Holidays', icon: CalendarDays },
  { to: '/leaves', label: 'Leaves', icon: ClipboardList },
]

const pageDetails: Record<string, { title: string; subtitle: string }> = {
  '/': { title: 'Dashboard', subtitle: 'Roster health and team overview' },
  '/roster': { title: 'Monthly Roster', subtitle: 'Company-wide view and daily assignments' },
  '/coverage': { title: 'Brand Coverage', subtitle: 'Who covers each process, every day' },
  '/conflicts': { title: 'Conflicts', subtitle: 'Resolve issues before publishing' },
  '/employees': { title: 'Employees', subtitle: 'Manage team members and assignments' },
  '/brands': { title: 'Brands & Processes', subtitle: 'Operating calendars and minimum coverage' },
  '/pods': { title: 'Pods', subtitle: 'Organize employees into operational teams' },
  '/holidays': { title: 'Holidays', subtitle: 'Manage public holidays and coverage overrides' },
  '/leaves': { title: 'Leaves', subtitle: 'Manage leave requests and roster impact' },
}

function currentMonth(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

function parseMonth(month: string): { year: number; month: number } {
  const [year, value] = month.split('-').map(Number)
  return { year, month: value }
}

function AppLayout() {
  const navigate = useNavigate()
  const location = useLocation()
  const [month, setMonth] = useState(currentMonth)
  const [roster, setRosterState] = useState<RosterView | null>(null)
  const [validation, setValidation] = useState<ValidationResult | null>(null)
  const [loadingRoster, setLoadingRoster] = useState(true)
  const [mobileNavOpen, setMobileNavOpen] = useState(false)
  const [toast, setToast] = useState<ToastMessage | null>(null)
  const details = pageDetails[location.pathname] ?? pageDetails['/']

  const notify = useCallback((message: string, kind: ToastMessage['kind'] = 'success') => {
    setToast({ id: Date.now(), message, kind })
  }, [])

  const { year, month: monthNumber } = useMemo(() => parseMonth(month), [month])

  useEffect(() => {
    let active = true
    getRoster(year, monthNumber)
      .then((currentRoster) => {
        if (!active) return
        setRosterState(currentRoster)
        setValidation(null)
      })
      .catch((error: unknown) => {
        if (!active) return
        setRosterState(null)
        setValidation(null)
        if (!(error instanceof ApiError && error.status === 404)) {
          notify(error instanceof Error ? error.message : 'Could not load the roster.', 'error')
        }
      })
      .finally(() => {
        if (active) setLoadingRoster(false)
      })
    return () => {
      active = false
    }
  }, [monthNumber, notify, year])

  useEffect(() => {
    if (!toast) return
    const timer = window.setTimeout(() => setToast(null), 4200)
    return () => window.clearTimeout(timer)
  }, [toast])

  const setRoster = useCallback((nextRoster: RosterView) => {
    setRosterState(nextRoster)
    setValidation(null)
  }, [])

  const handleGenerate = async () => {
    try {
      const result = await generateRoster(year, monthNumber)
      setRosterState(result.roster)
      setValidation(result.validation)
      notify(`${monthTitle(month)} roster generated.`, 'success')
      navigate('/roster')
    } catch (error) {
      notify(error instanceof Error ? error.message : 'Roster generation failed.', 'error')
    }
  }

  const handleValidate = async () => {
    if (!roster) {
      notify('Generate a roster for this month before validating it.', 'info')
      return
    }
    try {
      setValidation(await validateRoster(roster.rosterId))
      navigate('/conflicts')
      notify('Roster validation is up to date.', 'success')
    } catch (error) {
      notify(error instanceof Error ? error.message : 'Could not validate this roster.', 'error')
    }
  }

  const context: WorkspaceContext = {
    month,
    roster,
    validation,
    loadingRoster,
    setRoster,
    notify,
  }

  return (
    <div className="app-shell">
      {mobileNavOpen && (
        <button
          className="mobile-backdrop"
          aria-label="Close navigation"
          onClick={() => setMobileNavOpen(false)}
        />
      )}
      <aside className={`sidebar ${mobileNavOpen ? 'sidebar-open' : ''}`}>
        <div className="brand-lockup">
          <div className="brand-mark">R</div>
          <span>RosterIQ</span>
          <button
            className="icon-button mobile-close"
            aria-label="Close navigation"
            onClick={() => setMobileNavOpen(false)}
          >
            <X size={18} />
          </button>
        </div>
        <div className="sidebar-label">MENU</div>
        <nav className="side-nav" aria-label="Main navigation">
          {navigation.map(({ to, label, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              onClick={() => setMobileNavOpen(false)}
              className={({ isActive }) => `nav-item ${isActive ? 'nav-active' : ''}`}
            >
              <Icon size={18} strokeWidth={2.2} />
              <span>{label}</span>
              {label === 'Conflicts' && issueCount(validation, 'MANDATORY') > 0 ? (
                <span className="nav-count">{issueCount(validation, 'MANDATORY')}</span>
              ) : null}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="user-avatar">OM</div>
          <div className="user-meta">
            <strong>Ops Manager</strong>
            <span>Administrator · local</span>
          </div>
          <ChevronDown size={16} className="muted" />
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <button className="icon-button mobile-menu" aria-label="Open navigation" onClick={() => setMobileNavOpen(true)}>
            <Menu size={20} />
          </button>
          <div className="page-heading">
            <h1>{details.title}</h1>
            <p>{details.subtitle} · {monthTitle(month)}</p>
          </div>
          <div className="top-actions">
            <button className="button button-outline manager-button">
              <CircleHelp size={15} />
              View as: <strong>Manager</strong>
              <ChevronDown size={14} />
            </button>
            <label className="month-picker">
              <span className="sr-only">Roster month</span>
              <input
                type="month"
                aria-label="Roster month"
                value={month}
                onChange={(event) => {
                  const nextMonth = event.target.value
                  if (nextMonth) {
                    setLoadingRoster(true)
                    setMonth(nextMonth)
                  }
                }}
              />
            </label>
            <button className="button button-outline" onClick={() => void handleValidate()}>
              Validate
            </button>
            {roster && (
              <button
                className="button button-outline"
                disabled={roster.status === 'PUBLISHED'}
                onClick={async () => {
                  try {
                    const latest = validation ?? await validateRoster(roster.rosterId)
                    if (issueCount(latest, 'MANDATORY') > 0) {
                      setValidation(latest)
                      notify('Resolve mandatory issues before publishing.', 'error')
                      navigate('/conflicts')
                      return
                    }
                    const published = await publishRoster(roster.rosterId)
                    setRosterState({ ...roster, status: 'PUBLISHED' })
                    setValidation(published.validation)
                    notify('Roster published successfully.')
                  } catch (error) {
                    notify(error instanceof Error ? error.message : 'Roster could not be published.', 'error')
                  }
                }}
              >
                {roster.status === 'PUBLISHED' ? 'Published' : 'Publish'}
              </button>
            )}
            <button className="button button-primary" onClick={() => void handleGenerate()}>
              Generate Roster
            </button>
          </div>
        </header>

        <div className="page-content">
          <Outlet context={context} />
        </div>
      </main>
      {toast && (
        <div className={`toast toast-${toast.kind}`} role="status" key={toast.id}>
          <span className="toast-dot" />
          {toast.message}
          <button className="icon-button" aria-label="Dismiss notification" onClick={() => setToast(null)}>
            <X size={15} />
          </button>
        </div>
      )}
    </div>
  )
}

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<AppLayout />}>
          <Route index element={<DashboardPage />} />
          <Route path="roster" element={<RosterPage />} />
          <Route path="coverage" element={<BrandCoveragePage />} />
          <Route path="conflicts" element={<ConflictsPage />} />
          <Route path="employees" element={<EmployeesPage />} />
          <Route path="brands" element={<BrandProcessPage />} />
          <Route path="pods" element={<PodsPage />} />
          <Route path="holidays" element={<HolidaysPage />} />
          <Route path="leaves" element={<LeavesPage />} />
        </Route>
      </Routes>
    </BrowserRouter>
  )
}

export default App
