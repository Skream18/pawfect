import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { authApi } from './client'
import { AuthContext } from './context'
import type { Persona } from './demoAccounts'
import { demoSignIn } from './mockAuth'
import type { AuthUser, Session } from './types'

const SESSION_KEY = 'pawfect.session'
const SEEN_KEY = 'pawfect.seenAccount'

function read(key: string) {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function write(key: string, value: string | null) {
  try {
    if (value === null) localStorage.removeItem(key)
    else localStorage.setItem(key, value)
  } catch {
    // Not remembered across reloads; still signed in for this visit.
  }
}

/** Keeps the person signed in across reloads by storing the session token. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null | undefined>(() => (read(SESSION_KEY) ? undefined : null))
  const [seenBefore, setSeenBefore] = useState(() => read(SEEN_KEY) === '1')

  useEffect(() => {
    const token = read(SESSION_KEY)
    if (!token) return
    let live = true
    authApi
      .currentSession(token)
      .then((found) => {
        if (!live) return
        if (!found) write(SESSION_KEY, null)
        setUser(found)
      })
      .catch(() => live && setUser(null))
    return () => {
      live = false
    }
  }, [])

  const signedIn = useCallback((session: Session) => {
    write(SESSION_KEY, session.token)
    write(SEEN_KEY, '1')
    setSeenBefore(true)
    setUser(session.user)
  }, [])

  const signOut = useCallback(async () => {
    const token = read(SESSION_KEY)
    write(SESSION_KEY, null)
    setUser(null)
    if (token) await authApi.signOut(token)
  }, [])

  const signInAsDemo = useCallback((persona: Persona) => signedIn(demoSignIn(persona.userId)), [signedIn])

  const value = useMemo(
    () => ({ user, seenBefore, signedIn, signOut, signInAsDemo }),
    [user, seenBefore, signedIn, signOut, signInAsDemo],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
