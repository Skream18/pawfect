import { useCallback, useMemo, useState, type ReactNode } from 'react'
import { ViewAsContext } from './context'
import { PERSONAS, type Persona } from './personas'

/*
 * TEMPORARY stand-in for sign-in. "Find a sitter" puts you in the owner experience and "Become a sitter" in
 * the sitter experience; the choice is kept in localStorage as viewAsRole. Delete this folder and the demo
 * bar once real authentication exists.
 */
const KEY = 'pawfect.viewAsRole'

function read(): Persona | null {
  try {
    const raw = localStorage.getItem(KEY)
    if (!raw) return null
    const { role, userId } = JSON.parse(raw) as Persona
    return PERSONAS.find((p) => p.role === role && p.userId === userId) ?? null
  } catch {
    return null
  }
}

export function ViewAsProvider({ children }: { children: ReactNode }) {
  const [viewAsRole, setState] = useState<Persona | null>(read)

  const setViewAsRole = useCallback((persona: Persona) => {
    setState(persona)
    try {
      localStorage.setItem(KEY, JSON.stringify({ role: persona.role, userId: persona.userId }))
    } catch {
      // Not remembered across reloads; still works for this visit.
    }
  }, [])

  const value = useMemo(() => ({ viewAsRole, setViewAsRole }), [viewAsRole, setViewAsRole])
  return <ViewAsContext.Provider value={value}>{children}</ViewAsContext.Provider>
}
