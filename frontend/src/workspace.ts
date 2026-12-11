import { useOutletContext } from 'react-router-dom'
import type { RosterView, ValidationResult } from './types'

interface ToastMessage {
  id: number
  message: string
  kind: 'success' | 'error' | 'info'
}

export interface WorkspaceContext {
  month: string
  roster: RosterView | null
  validation: ValidationResult | null
  loadingRoster: boolean
  setRoster: (roster: RosterView) => void
  notify: (message: string, kind?: ToastMessage['kind']) => void
}

export function useWorkspace(): WorkspaceContext {
  return useOutletContext<WorkspaceContext>()
}
