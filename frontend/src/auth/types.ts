import type { Actor } from '../api/errors'

/** The signed-in person. Everything the screens know about "me". */
export interface AuthUser extends Actor {
  name: string
  email: string
}

/** The roles people can register as. Admins are created by Pawfect, never through sign-up. */
export type SignUpRole = 'OWNER' | 'SITTER'

export const MIN_PASSWORD = 8

export interface Session {
  token: string
  user: AuthUser
}

/** A code was emailed. The screen counts down to resendAt before offering "Resend". */
export interface CodeSent {
  email: string
  resendAt: number
}

export type CodePurpose = 'REGISTER' | 'LOGIN'

/**
 * Everything sign-up and sign-in need from the backend. The mock implements it today; the real server
 * replaces it, and no screen changes. Failures throw ApiError with a code:
 * INVALID_EMAIL, EMAIL_TAKEN (same role), EMAIL_TAKEN_OTHER_ROLE, BAD_CREDENTIALS, NO_CODE, BAD_CODE,
 * CODE_EXPIRED, TOO_MANY_TRIES, RESEND_TOO_SOON, WEAK_PASSWORD, BAD_TICKET.
 */
export interface AuthApi {
  /** Step 1 of sign-up: checks the email is free (for any role) and emails a code. */
  startRegistration(email: string, role: SignUpRole): Promise<CodeSent>
  /** Step 2: proves the email. Returns a short-lived ticket for step 3. */
  verifyRegistrationCode(email: string, code: string): Promise<{ ticket: string }>
  /** Step 3: creates the account and signs in. */
  completeRegistration(input: { ticket: string; name: string; password: string }): Promise<Session>
  /** Sign-in step 1: checks the password and emails a code. */
  startLogin(email: string, password: string): Promise<CodeSent>
  /** Sign-in step 2. */
  verifyLoginCode(email: string, code: string): Promise<Session>
  resendCode(email: string, purpose: CodePurpose): Promise<CodeSent>
  /** Who a stored token belongs to, or null once it has expired or been signed out. */
  currentSession(token: string): Promise<AuthUser | null>
  signOut(token: string): Promise<void>
}
