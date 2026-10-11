import { createContext, useContext } from 'react'
import { DEFAULT_ADMIN, DEFAULT_OWNER, DEFAULT_SITTER, type Persona } from './personas'

// TEMPORARY stand-in for sign-in; see ViewAsProvider.
export interface ViewAs {
  viewAsRole: Persona | null
  setViewAsRole: (persona: Persona) => void
}

export const ViewAsContext = createContext<ViewAs | null>(null)

export function useViewAs() {
  const context = useContext(ViewAsContext)
  if (!context) throw new Error('useViewAs needs ViewAsProvider')
  return context
}

/** The persona for an area: keeps the current one if it has the right role, otherwise picks the default. */
export function personaFor(role: Persona['role'], current: Persona | null) {
  if (current?.role === role) return current
  return { OWNER: DEFAULT_OWNER, SITTER: DEFAULT_SITTER, ADMIN: DEFAULT_ADMIN }[role]
}
