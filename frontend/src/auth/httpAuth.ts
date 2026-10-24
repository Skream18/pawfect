import { ApiError } from '../api/errors'
import { getDb, save } from '../api/mock/store'
import { mockAuth } from './mockAuth'
import type { AuthApi, AuthUser, CodePurpose, CodeSent, Session, SignUpRole } from './types'

/*
 * Sign-up, log-in and password reset against the real backend (hk.pawfect.auth): emailed one-time codes, BCrypt
 * passwords and signed JWTs. Switched on with VITE_AUTH_BACKEND=true (see auth/client.ts); the screens only see
 * AuthApi, so none of them change. The demo bar's "Switch to" still signs in through the mock, and those sessions
 * keep working here.
 */

interface BackendUser {
  id: string
  email: string
  name: string
  role: AuthUser['role']
}

interface BackendToken {
  accessToken: string
  user: BackendUser
}

interface BackendCodeSent {
  email: string
  resendAt: string
}

interface BackendTicket {
  ticket: string
}

interface Problem {
  detail?: string
  code?: string
}

const BACKEND_DOWN = 'Can’t reach the Pawfect server. Start the backend (./mvnw spring-boot:run), then try again.'

/** The role chosen at sign-up step 1, so "Resend code" can ask for a REGISTER code again. */
const signUpRoles = new Map<string, SignUpRole>()

const normalise = (email: string) => email.trim().toLowerCase()
/** Backend tokens are JWTs (three dot-separated parts); the mock's demo sessions are plain hex. */
const isJwt = (token: string) => token.split('.').length === 3

async function call<T>(path: string, init: RequestInit = {}, token?: string): Promise<T> {
  let response: Response
  try {
    response = await fetch(path, {
      ...init,
      headers: {
        ...(init.body ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...init.headers,
      },
    })
  } catch {
    throw new ApiError(503, BACKEND_DOWN)
  }
  if (!response.ok) {
    const problem = ((await response.json().catch(() => null)) ?? {}) as Problem
    if (!problem.code && (response.status === 502 || response.status === 503 || response.status === 504)) {
      throw new ApiError(503, BACKEND_DOWN)
    }
    throw new ApiError(response.status, problem.detail ?? response.statusText, problem.code)
  }
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

const post = <T>(path: string, body: unknown) => call<T>(path, { method: 'POST', body: JSON.stringify(body) })

const toUser = (user: BackendUser): AuthUser => ({ role: user.role, userId: user.id, name: user.name, email: user.email })

/** The app's screens look people up by id in the demo data; add real accounts there so names show. */
function rememberPerson(user: AuthUser) {
  const demo = getDb()
  const person = demo.people.find((p) => p.id === user.userId)
  if (person) {
    if (person.name === user.name) return
    person.name = user.name
  } else {
    demo.people.push({ id: user.userId, name: user.name })
  }
  save()
}

function toSession(token: BackendToken): Session {
  const user = toUser(token.user)
  rememberPerson(user)
  return { token: token.accessToken, user }
}

async function requestCode(email: string, purpose: CodePurpose, role?: SignUpRole): Promise<CodeSent> {
  const sent = await post<BackendCodeSent>('/api/auth/otp/request', { email, purpose, ...(role ? { role } : {}) })
  return { email: sent.email, resendAt: Date.parse(sent.resendAt) }
}

async function verifyCode(rawEmail: string, purpose: CodePurpose, code: string) {
  const { ticket } = await post<BackendTicket>('/api/auth/otp/verify', {
    email: normalise(rawEmail),
    purpose,
    code: code.trim(),
  })
  return { ticket }
}

export const httpAuth: AuthApi = {
  async startRegistration(rawEmail, role) {
    const email = normalise(rawEmail)
    const sent = await requestCode(email, 'REGISTER', role)
    signUpRoles.set(email, role)
    return sent
  },

  verifyRegistrationCode: (email, code) => verifyCode(email, 'REGISTER', code),

  async completeRegistration({ ticket, name, password }) {
    return toSession(await post<BackendToken>('/api/auth/register', { ticket, name: name.trim(), password }))
  },

  async login(rawEmail, password) {
    return toSession(await post<BackendToken>('/api/auth/login', { email: normalise(rawEmail), password }))
  },

  startPasswordReset: (rawEmail) => requestCode(normalise(rawEmail), 'RESET_PASSWORD'),

  verifyPasswordResetCode: (email, code) => verifyCode(email, 'RESET_PASSWORD', code),

  async completePasswordReset({ ticket, password }) {
    return toSession(await post<BackendToken>('/api/auth/password/reset', { ticket, password }))
  },

  async resendCode(rawEmail, purpose) {
    const email = normalise(rawEmail)
    return requestCode(email, purpose, purpose === 'REGISTER' ? signUpRoles.get(email) : undefined)
  },

  async currentSession(token) {
    if (!isJwt(token)) return mockAuth.currentSession(token)
    try {
      const user = toUser(await call<BackendUser>('/api/auth/me', {}, token))
      rememberPerson(user)
      return user
    } catch (e) {
      if (e instanceof ApiError && (e.status === 401 || e.status === 403)) return null
      throw e
    }
  },

  async signOut(token) {
    // Backend tokens are stateless: forgetting the token (done by AuthProvider) is the sign-out.
    if (!isJwt(token)) await mockAuth.signOut(token)
  },
}
