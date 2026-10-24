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

/** What an emailed code is for: confirming the email at sign-up, or choosing a new password. */
export type CodePurpose = 'REGISTER' | 'RESET_PASSWORD'

/**
 * Everything sign-up and sign-in need from the backend. The mock implements it, and so does the real server's
 * client (httpAuth); no screen changes between them. Failures throw ApiError with a code:
 * INVALID_EMAIL, EMAIL_TAKEN (same role), EMAIL_TAKEN_OTHER_ROLE, BAD_CREDENTIALS, ACCOUNT_LOCKED, NO_CODE,
 * BAD_CODE, CODE_EXPIRED, TOO_MANY_TRIES, RESEND_TOO_SOON, WEAK_PASSWORD, NAME_REQUIRED, BAD_TICKET.
 */
export interface AuthApi {
  /** Step 1 of sign-up: checks the email is free (for any role) and emails a code. */
  startRegistration(email: string, role: SignUpRole): Promise<CodeSent>
  /** Step 2: proves the email. Returns a short-lived ticket for step 3. */
  verifyRegistrationCode(email: string, code: string): Promise<{ ticket: string }>
  /** Step 3: creates the account with a name and password, and signs in. */
  completeRegistration(input: { ticket: string; name: string; password: string }): Promise<Session>
  /** Log in with the email and password chosen at sign-up. No code. */
  login(email: string, password: string): Promise<Session>
  /**
   * "Forgot password?" step 1: emails a code. An email without an account gets the same answer and no email,
   * so the form doesn't reveal who has an account.
   */
  startPasswordReset(email: string): Promise<CodeSent>
  /** Step 2: proves the email. Returns a short-lived ticket for step 3. */
  verifyPasswordResetCode(email: string, code: string): Promise<{ ticket: string }>
  /** Step 3: sets the new password and signs in. */
  completePasswordReset(input: { ticket: string; password: string }): Promise<Session>
  resendCode(email: string, purpose: CodePurpose): Promise<CodeSent>
  /** Who a stored token belongs to, or null once it has expired or been signed out. */
  currentSession(token: string): Promise<AuthUser | null>
  signOut(token: string): Promise<void>
}
