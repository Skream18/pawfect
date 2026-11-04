import { ApiError } from '../api/errors'
import { getDb, latency, save, subscribe } from '../api/mock/store'
import { DEMO_PASSWORD, PERSONAS } from './demoAccounts'
import { dismissDemoEmail, sendDemoEmail } from './inbox'
import { MIN_PASSWORD, type AuthApi, type AuthUser, type CodePurpose, type CodeSent, type Session, type SignUpRole } from './types'

/*
 * TEMPORARY: sign-up and sign-in that live in this browser. Accounts are kept under their own key, apart from
 * the demo data, so "Reset demo data" doesn't delete anyone's account. Codes "arrive" in the demo inbox.
 * The real server replaces this file; the screens only see AuthApi.
 */
const KEY = 'pawfect.auth'
const CODE_TTL_MS = 10 * 60_000
const RESEND_AFTER_MS = 30_000
const MAX_TRIES = 5
const TICKET_TTL_MS = 30 * 60_000


interface AccountRecord extends AuthUser {
  salt: string
  hash: string
  /** Seeded demo accounts check against DEMO_PASSWORD instead of a hash. */
  demo?: boolean
}

interface PendingCode {
  email: string
  purpose: CodePurpose
  role?: SignUpRole
  code: string
  sentAt: number
  expiresAt: number
  tries: number
}

interface Ticket {
  ticket: string
  email: string
  role: SignUpRole
  /** Missing on tickets saved before password reset existed: those were all sign-ups. */
  purpose?: CodePurpose
  expiresAt: number
}

interface AuthDb {
  version: 1
  accounts: AccountRecord[]
  codes: PendingCode[]
  tickets: Ticket[]
  sessions: { token: string; userId: string }[]
}

const seed = (): AuthDb => ({
  version: 1,
  accounts: PERSONAS.map(({ note: _note, ...user }) => ({ ...user, salt: '', hash: '', demo: true })),
  codes: [],
  tickets: [],
  sessions: [],
})

function load(): AuthDb {
  try {
    const raw = localStorage.getItem(KEY)
    if (raw) {
      const parsed = JSON.parse(raw) as AuthDb
      if (parsed.version === 1) {
        // Add newly introduced test accounts without resetting existing users or sessions.
        for (const { note: _note, ...persona } of PERSONAS) {
          const existing = parsed.accounts.find(account => account.userId === persona.userId)
          if (existing?.demo) Object.assign(existing, persona)
          else if (!existing && !parsed.accounts.some(account => account.email === persona.email)) {
            parsed.accounts.push({ ...persona, salt: '', hash: '', demo: true })
          }
        }
        return parsed
      }
    }
  } catch {
    // Storage blocked or corrupt: start from the seed.
  }
  return seed()
}

let db = load()

function persist() {
  try {
    localStorage.setItem(KEY, JSON.stringify(db))
  } catch {
    // Accounts last for this visit only.
  }
}

window.addEventListener('storage', (e) => {
  if (e.key === KEY) db = load()
})

/** Every account needs a name in the demo data, or the app screens show its id. Re-added after a reset. */
function syncPeople() {
  const demo = getDb()
  const missing = db.accounts.filter((a) => !demo.people.some((p) => p.id === a.userId))
  if (!missing.length) return
  demo.people.push(...missing.map((a) => ({ id: a.userId, name: a.name })))
  save()
}
syncPeople()
subscribe(syncPeople)

const normalise = (email: string) => email.trim().toLowerCase()
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/
const randomHex = (bytes: number) =>
  Array.from(crypto.getRandomValues(new Uint8Array(bytes)), (b) => b.toString(16).padStart(2, '0')).join('')
const ROLE_NAME: Record<AuthUser['role'], string> = { OWNER: 'a pet owner', SITTER: 'a pet sitter', ADMIN: 'Pawfect staff' }

async function hash(password: string, salt: string) {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(`${salt}:${password}`))
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, '0')).join('')
}

async function passwordMatches(account: AccountRecord, password: string) {
  if (account.demo) return password === DEMO_PASSWORD
  return (await hash(password, account.salt)) === account.hash
}

const userOf = ({ role, userId, name, email }: AccountRecord): AuthUser => ({ role, userId, name, email })

function newSession(account: AccountRecord): Session {
  const token = randomHex(24)
  db.sessions.push({ token, userId: account.userId })
  persist()
  return { token, user: userOf(account) }
}

function issueCode(email: string, purpose: CodePurpose, role?: SignUpRole): CodeSent {
  const t = Date.now()
  const previous = db.codes.find((c) => c.email === email && c.purpose === purpose)
  if (previous && t < previous.sentAt + RESEND_AFTER_MS) {
    const wait = Math.ceil((previous.sentAt + RESEND_AFTER_MS - t) / 1000)
    throw new ApiError(429, `Wait ${wait} seconds before asking for another code.`, 'RESEND_TOO_SOON')
  }
  const code = String(crypto.getRandomValues(new Uint32Array(1))[0] % 1_000_000).padStart(6, '0')
  db.codes = db.codes.filter((c) => !(c.email === email && c.purpose === purpose))
  db.codes.push({ email, purpose, role: role ?? previous?.role, code, sentAt: t, expiresAt: t + CODE_TTL_MS, tries: 0 })
  persist()
  sendDemoEmail({
    to: email,
    subject: purpose === 'REGISTER' ? 'Confirm your email for Pawfect' : 'Reset your Pawfect password',
    code,
  })
  return { email, resendAt: t + RESEND_AFTER_MS }
}

/** Checks a code and uses it up. Wrong guesses count against it. */
function consumeCode(email: string, purpose: CodePurpose, code: string): PendingCode {
  const pending = db.codes.find((c) => c.email === email && c.purpose === purpose)
  if (!pending) throw new ApiError(400, 'That code has been used or replaced. Ask for a new one.', 'NO_CODE')
  if (Date.now() > pending.expiresAt) throw new ApiError(400, 'That code has expired. Ask for a new one.', 'CODE_EXPIRED')
  if (pending.tries >= MAX_TRIES) throw new ApiError(429, 'Too many wrong tries. Ask for a new code.', 'TOO_MANY_TRIES')
  if (code.trim() !== pending.code) {
    pending.tries += 1
    persist()
    const left = MAX_TRIES - pending.tries
    if (left <= 0) throw new ApiError(429, 'Too many wrong tries. Ask for a new code.', 'TOO_MANY_TRIES')
    throw new ApiError(400, `That code isn’t right. ${left} ${left === 1 ? 'try' : 'tries'} left.`, 'BAD_CODE')
  }
  db.codes = db.codes.filter((c) => c !== pending)
  persist()
  dismissDemoEmail()
  return pending
}

const findAccount = (email: string) => db.accounts.find((a) => a.email === email)

/** For an email without an account: the same answer as a real send, but nothing is sent. */
const pretendSent = (email: string): CodeSent => ({ email, resendAt: Date.now() + RESEND_AFTER_MS })

function newTicket(email: string, purpose: CodePurpose, role: SignUpRole) {
  const ticket: Ticket = { ticket: randomHex(16), email, role, purpose, expiresAt: Date.now() + TICKET_TTL_MS }
  db.tickets = db.tickets.filter((t) => !(t.email === email && (t.purpose ?? 'REGISTER') === purpose)).concat(ticket)
  persist()
  return { ticket: ticket.ticket }
}

function takeTicket(ticket: string, purpose: CodePurpose): Ticket {
  const found = db.tickets.find((t) => t.ticket === ticket && (t.purpose ?? 'REGISTER') === purpose)
  if (!found || Date.now() > found.expiresAt) {
    throw new ApiError(
      400,
      purpose === 'REGISTER'
        ? 'This sign-up has timed out. Start again with your email.'
        : 'This password reset has timed out. Start again with your email.',
      'BAD_TICKET',
    )
  }
  return found
}

function checkPassword(password: string) {
  if (password.length < MIN_PASSWORD) {
    throw new ApiError(400, `Use at least ${MIN_PASSWORD} characters.`, 'WEAK_PASSWORD')
  }
}

export const mockAuth: AuthApi = {
  async startRegistration(rawEmail, role) {
    await latency()
    const email = normalise(rawEmail)
    if (!EMAIL.test(email)) throw new ApiError(400, 'Enter an email address like name@example.com.', 'INVALID_EMAIL')
    const existing = findAccount(email)
    if (existing?.role === role) {
      throw new ApiError(409, 'You already have an account with this email. Log in instead.', 'EMAIL_TAKEN')
    }
    if (existing) {
      throw new ApiError(
        409,
        `This email is already registered as ${ROLE_NAME[existing.role]}. Each email can hold one account type, so use a different email.`,
        'EMAIL_TAKEN_OTHER_ROLE',
      )
    }
    return issueCode(email, 'REGISTER', role)
  },

  async verifyRegistrationCode(rawEmail, code) {
    await latency()
    const email = normalise(rawEmail)
    const pending = consumeCode(email, 'REGISTER', code)
    return newTicket(email, 'REGISTER', pending.role ?? 'OWNER')
  },

  async completeRegistration({ ticket, name, password }) {
    await latency()
    const found = takeTicket(ticket, 'REGISTER')
    if (!name.trim()) throw new ApiError(400, 'Enter your name.', 'NAME_REQUIRED')
    checkPassword(password)
    if (findAccount(found.email)) throw new ApiError(409, 'You already have an account. Log in instead.', 'EMAIL_TAKEN')

    const salt = randomHex(16)
    const account: AccountRecord = {
      role: found.role,
      userId: `u-${randomHex(5)}`,
      name: name.trim(),
      email: found.email,
      salt,
      hash: await hash(password, salt),
    }
    db.accounts.push(account)
    db.tickets = db.tickets.filter((t) => t !== found)
    persist()
    syncPeople()
    return newSession(account)
  },

  async login(rawEmail, password) {
    await latency()
    const email = normalise(rawEmail)
    const account = findAccount(email)
    // One message for both, so the form doesn't reveal which emails have accounts.
    if (!account || !(await passwordMatches(account, password))) {
      throw new ApiError(401, 'Email or password is incorrect.', 'BAD_CREDENTIALS')
    }
    return newSession(account)
  },

  async startPasswordReset(rawEmail) {
    await latency()
    const email = normalise(rawEmail)
    if (!EMAIL.test(email)) throw new ApiError(400, 'Enter an email address like name@example.com.', 'INVALID_EMAIL')
    if (!findAccount(email)) return pretendSent(email)
    return issueCode(email, 'RESET_PASSWORD')
  },

  async verifyPasswordResetCode(rawEmail, code) {
    await latency()
    const email = normalise(rawEmail)
    consumeCode(email, 'RESET_PASSWORD', code)
    const account = findAccount(email)
    return newTicket(email, 'RESET_PASSWORD', account?.role === 'SITTER' ? 'SITTER' : 'OWNER')
  },

  async completePasswordReset({ ticket, password }) {
    await latency()
    checkPassword(password)
    const found = takeTicket(ticket, 'RESET_PASSWORD')
    const account = findAccount(found.email)
    if (!account) throw new ApiError(400, 'This password reset has timed out. Start again with your email.', 'BAD_TICKET')
    account.salt = randomHex(16)
    account.hash = await hash(password, account.salt)
    account.demo = false
    db.tickets = db.tickets.filter((t) => t !== found)
    persist()
    return newSession(account)
  },

  async resendCode(rawEmail, purpose) {
    await latency()
    const email = normalise(rawEmail)
    if (!db.codes.some((c) => c.email === email && c.purpose === purpose)) {
      if (purpose === 'RESET_PASSWORD' && !findAccount(email)) return pretendSent(email)
      throw new ApiError(400, 'Start again with your email.', 'NO_CODE')
    }
    return issueCode(email, purpose)
  },

  async currentSession(token) {
    const session = db.sessions.find((s) => s.token === token)
    const account = session && db.accounts.find((a) => a.userId === session.userId)
    return account ? userOf(account) : null
  },

  async signOut(token) {
    db.sessions = db.sessions.filter((s) => s.token !== token)
    persist()
  },
}

/** TEMPORARY: the demo bar's "Switch to", which signs in as a seeded person without a password or code. */
export function demoSignIn(userId: string): Session {
  const account = db.accounts.find((a) => a.userId === userId)
  if (!account) throw new ApiError(404, 'No such demo account.')
  return newSession(account)
}
