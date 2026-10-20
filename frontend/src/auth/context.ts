import { createContext, useContext } from 'react'
import type { Persona } from './demoAccounts'
import type { AuthUser, Session } from './types'

export interface Auth {
  /** undefined while the stored session is being checked; null when signed out. */
  user: AuthUser | null | undefined
  /** True once anyone has signed in or registered on this device, so the account menu leads with Log in. */
  seenBefore: boolean
  signedIn: (session: Session) => void
  signOut: () => Promise<void>
  /** TEMPORARY: demo shortcut used by the demo bar. */
  signInAsDemo: (persona: Persona) => void
}

export const AuthContext = createContext<Auth | null>(null)

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth needs AuthProvider')
  return context
}
