import type { AuthUser } from './types'

export const ROLE_HOME: Record<AuthUser['role'], string> = {
  OWNER: '/owner',
  SITTER: '/sitter',
  ADMIN: '/admin',
}

export const ROLE_LABEL: Record<AuthUser['role'], string> = {
  OWNER: 'Pet owner',
  SITTER: 'Pet sitter',
  ADMIN: 'Pawfect admin',
}

/** Where to go after signing in: the ?next= page if it's inside this person's area, else their home. */
export function landingFor(user: AuthUser, next: string | null) {
  const home = ROLE_HOME[user.role]
  if (next && next.startsWith('/') && !next.startsWith('//') && (next === home || next.startsWith(`${home}/`))) return next
  return home
}
