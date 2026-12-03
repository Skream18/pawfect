import type { BookingActionInput, BookingRequest, PawfectApi } from '../client'
import { ApiError, type Actor } from '../errors'
import { addPhotoUpdate, demo } from '../mock/mockApi'
import { firstName, getDb, save, subscribe as mockSubscribe, systemMessage } from '../mock/store'
import type { ApplicationActionInput, BookingQuote, Message, SitterProfileDraft, VerificationUpload } from '../provisional'
import type { BookingReview } from '../schema'
import type { BookingAction, BookingView, DocumentKind, TransactionView, VerificationAction, VerificationApplicationView } from '../types'
import { shortDate } from '../../lib/format'

/** Booking actions the backend runs as their own endpoint. Sending messages and photos only needs a permission check. */
const ACTION_PATHS: Partial<Record<BookingAction, string>> = {
  ACCEPT: 'accept',
  DECLINE: 'decline',
  CANCEL: 'cancel',
  PAY: 'pay',
  CHECK_IN: 'check-in',
  CHECK_OUT: 'check-out',
  LEAVE_REVIEW: 'review',
}

// --- Change notifications ------------------------------------------------------------------------------
// Screens reload when the API says something changed. The mock says so itself; for the backend, this client
// says so after every change it makes, when another tab makes one, and every few seconds, so a sitter's accept
// shows up on the owner's screen without a refresh.

const POLL_MS = 5_000
const listeners = new Set<() => void>()
const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel('pawfect-backend')

const emit = () => listeners.forEach((listener) => listener())

export function changed() {
  emit()
  channel?.postMessage('changed')
}

channel?.addEventListener('message', emit)
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'visible') emit()
})
setInterval(() => {
  if (document.visibilityState !== 'visible' || listeners.size === 0) return
  void keepClockInStep()
  emit()
}, POLL_MS)

// --- Demo clock -------------------------------------------------------------------------------------------
// The backend keeps its own copy of the demo clock's offset, in memory. Keep it equal to the browser's, so a
// "Skip" moves real bookings too, and put it back after the backend restarts.

async function keepClockInStep() {
  try {
    const current = await send<{ offsetMs: number }>('/api/demo/clock')
    if (current.offsetMs !== demo.aheadByMs()) await setBackendClock()
  } catch {
    // Backend not running: the next poll tries again.
  }
}

async function setBackendClock() {
  await send('/api/demo/clock', undefined, { method: 'PUT', body: JSON.stringify({ offsetMs: demo.aheadByMs() }) })
  changed()
}

/** The demo bar's controls, moving the browser's clock and the backend's together. */
export const demoClock = {
  advance(ms: number) {
    demo.advance(ms)
    void setBackendClock().catch(() => undefined)
  },
  advanceTo(moment: number) {
    demo.advanceTo(moment)
    void setBackendClock().catch(() => undefined)
  },
  reset() {
    demo.reset()
    void setBackendClock().catch(() => undefined)
  },
}

// --- Requests ---------------------------------------------------------------------------------------------

interface Problem {
  detail?: string
  code?: string
  from?: string
  to?: string
}

class ProblemError extends ApiError {
  readonly problem: Problem

  constructor(status: number, problem: Problem, fallback: string) {
    super(status, problem.detail ?? fallback, problem.code)
    this.problem = problem
  }
}

// Several screens ask for the same thing at the same moment (the header, the page and the demo bar all want the account
// status, for example), and each answer costs a round trip to a faraway database. Identical GETs in flight share one request.
const inFlight = new Map<string, Promise<unknown>>()

export function send<T>(path: string, actor?: Actor, init: RequestInit = {}): Promise<T> {
  const isGet = (init.method ?? 'GET').toUpperCase() === 'GET' && !init.body
  if (!isGet) {
    // A change makes any answer already on its way out of date: later reads must not join those requests.
    inFlight.clear()
    return request<T>(path, actor, init).finally(() => inFlight.clear())
  }
  const key = `${actor ? `${actor.role}:${actor.userId}` : ''} ${JSON.stringify(init.headers ?? {})} ${path}`
  let shared = inFlight.get(key) as Promise<T> | undefined
  if (!shared) {
    shared = request<T>(path, actor, init).finally(() => inFlight.delete(key))
    inFlight.set(key, shared)
  }
  // Each caller gets its own copy, so one screen changing its data can't change another's.
  return shared.then((value) => (value === undefined ? value : structuredClone(value)))
}

async function request<T>(path: string, actor?: Actor, init: RequestInit = {}): Promise<T> {
  let response: Response
  const form = typeof FormData !== 'undefined' && init.body instanceof FormData
  try {
    response = await fetch(path, {
      ...init,
      headers: {
        ...(actor ? { 'X-Pawfect-Actor': `${actor.role}:${actor.userId}` } : {}),
        ...(init.body && !form ? { 'Content-Type': 'application/json' } : {}),
        ...init.headers,
      },
    })
  } catch {
    throw new ApiError(503, BACKEND_DOWN)
  }
  if (response.status === 502 || response.status === 503 || response.status === 504) throw new ApiError(503, BACKEND_DOWN)
  if (!response.ok) {
    const problem = ((await response.json().catch(() => null)) ?? {}) as Problem
    throw new ProblemError(response.status, problem, response.statusText)
  }
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

const BACKEND_DOWN = 'Can’t reach the booking server. Start it with ./run.sh, then try again.'

/** The nightly rate on the sitter's profile, which still lives in the browser until profiles get a backend. */
function rateOf(sitterId: string) {
  const sitter = getDb().sitters.find((s) => s.id === sitterId && s.approved)
  if (sitter) return sitter.nightlyRateMinor
  const live = liveRates.get(sitterId)
  if (live === undefined) throw new ApiError(404, 'This sitter isn’t available on Pawfect.')
  return live
}

/** Rates of sitters who exist only on the backend (they signed up and were approved), learned when they are listed. */
const liveRates = new Map<string, number>()
export const rememberRate = (sitterId: string, amountMinor: number) => void liveRates.set(sitterId, amountMinor)

/** Puts the sitter's name and the blocked nights into the backend's "not available" answer. */
function explainUnavailable(err: unknown, sitterId: string): unknown {
  if (!(err instanceof ProblemError) || err.problem.code !== 'SITTER_UNAVAILABLE') return err
  const { from, to } = err.problem
  const who = firstName(sitterId)
  const when = !from || !to ? 'for those dates' : from === to ? `on ${shortDate(from)}` : `from ${shortDate(from)} to ${shortDate(to)}`
  return new ApiError(409, `${who} isn’t available ${when}. Try different dates.`, 'SITTER_UNAVAILABLE')
}

function announce(b: BookingView, actor: Actor, action: BookingAction) {
  const sitter = firstName(b.sitterId)
  const who = firstName(actor.userId)
  const charge = [...b.transactions].reverse().find((t) => t.kind === 'BOOKING_CHARGE')
  const text: Partial<Record<BookingAction, string>> = {
    ACCEPT: `${sitter} accepted. Pay by the deadline to keep the dates.`,
    DECLINE: `${sitter} declined this request.`,
    CANCEL:
      b.cancellationReason === 'OWNER_WITHDREW'
        ? `${who} withdrew this request.`
        : b.transactions.some((t) => t.kind === 'REFUND')
          ? `${who} cancelled this booking. The full amount was refunded to the original payment method.`
          : `${who} cancelled this booking.`,
    PAY: charge?.method === 'WECHAT_PAY' ? 'Paid with WeChat Pay.' : 'Paid by card.',
    CHECK_IN: `${sitter} checked in.`,
    CHECK_OUT: `${sitter} checked out. The stay is complete.`,
  }
  if (text[action]) systemMessage(b.id, text[action])
}

const ACTION_ENDPOINTS: Partial<Record<VerificationAction, string>> = {
  START_REVIEW: 'start-review',
  START_BACKGROUND_CHECK: 'background-check',
  RECORD_BACKGROUND_CHECK_RESULT: 'background-check/result',
  REQUEST_REVISION: 'request-revision',
  APPROVE: 'approve',
  REJECT: 'reject',
}

function draftOf(profile: SitterProfileDraft & { documentsRequired?: boolean }): SitterProfileDraft {
  return {
    districtId: profile.districtId,
    bio: profile.bio,
    skills: profile.skills,
    petTypes: profile.petTypes,
    nightlyRate: profile.nightlyRate,
    radiusKm: profile.radiusKm,
  }
}

function verificationBody(action: VerificationAction, input: ApplicationActionInput): string | undefined {
  switch (action) {
    case 'START_BACKGROUND_CHECK':
      return JSON.stringify({ method: input.method ?? 'MANUAL' })
    case 'RECORD_BACKGROUND_CHECK_RESULT':
      return JSON.stringify({ passed: input.passed ?? false })
    case 'REQUEST_REVISION':
      return JSON.stringify({ note: input.note, deadline: input.deadline })
    case 'REJECT':
      return JSON.stringify({ reason: input.reason, reapplyAfter: input.reapplyAfter })
    default:
      return undefined
  }
}

function upload(files: VerificationUpload): FormData {
  const body = new FormData()
  if (files.governmentId) body.append('governmentId', files.governmentId)
  if (files.proofOfAddress) body.append('proofOfAddress', files.proofOfAddress)
  return body
}

/**
 * Bookings, the calendar, transactions, sitter profiles and verification talk to the Java API.
 * Sitter search, direct messages and sign-in stay on the mock.
 */
export const httpApi: Pick<
  PawfectApi,
  | 'listBookings'
  | 'getBooking'
  | 'quoteBooking'
  | 'requestBooking'
  | 'bookingAction'
  | 'getBookingReview'
  | 'listMessages'
  | 'sendMessage'
  | 'sendMedia'
  | 'listTransactions'
  | 'listUnavailableDates'
  | 'setDateUnavailable'
  | 'getMySitterProfile'
  | 'saveSitterProfile'
  | 'getApplicantProfile'
  | 'getMyApplication'
  | 'listApplications'
  | 'getApplication'
  | 'submitApplication'
  | 'applicationAction'
  | 'openVerificationDocument'
  | 'recordProviderResult'
  | 'subscribe'
> = {
  listBookings(actor) {
    return send<BookingView[]>('/api/bookings', actor)
  },

  getBooking(actor, id) {
    return send<BookingView>(`/api/bookings/${encodeURIComponent(id)}`, actor)
  },

  async quoteBooking(actor, sitterId, startDate, endDate): Promise<BookingQuote> {
    const params = new URLSearchParams({ sitterId, startDate, endDate, nightlyRateMinor: String(rateOf(sitterId)) })
    try {
      return await send<BookingQuote>(`/api/bookings/quote?${params}`, actor)
    } catch (err) {
      throw explainUnavailable(err, sitterId)
    }
  },

  async requestBooking(actor, request: BookingRequest) {
    let booking: BookingView
    try {
      booking = await send<BookingView>('/api/bookings', actor, {
        method: 'POST',
        body: JSON.stringify({
          sitterId: request.sitterId,
          pets: request.pets,
          startDate: request.startDate,
          endDate: request.endDate,
          nightlyRate: { amountMinor: rateOf(request.sitterId), currency: 'HKD' },
        }),
      })
    } catch (err) {
      throw explainUnavailable(err, request.sitterId)
    }
    systemMessage(booking.id, 'Request sent.')
    if (request.instructions?.trim()) {
      await httpApi.sendMessage(actor, booking.id, request.instructions.trim()).catch(() => undefined)
    }
    save()
    changed()
    return booking
  },

  async bookingAction(actor, id, action, input: BookingActionInput = {}) {
    if (action === 'LEAVE_REVIEW' && !(Number.isInteger(input.rating) && input.rating! >= 1 && input.rating! <= 5)) {
      throw new ApiError(400, 'Choose a rating from 1 to 5 stars.')
    }
    const path = ACTION_PATHS[action]
    if (!path) {
      // SEND_MESSAGE and SEND_PHOTO_UPDATE: the backend decides whether it's allowed; the chat stores it.
      const booking = await httpApi.getBooking(actor, id)
      if (!booking.allowedActions.includes(action)) throw new ApiError(409, 'You can’t do that on this booking now.')
      if (action === 'SEND_PHOTO_UPDATE') addPhotoUpdate(id, booking.sitterId)
      changed()
      return booking
    }

    const booking = await send<BookingView>(`/api/bookings/${encodeURIComponent(id)}/${path}`, actor, {
      method: 'POST',
      body: action === 'PAY' ? JSON.stringify({ method: input.method }) : action === 'LEAVE_REVIEW' ? JSON.stringify({ rating: input.rating, comment: input.comment }) : undefined,
    })
    announce(booking, actor, action)
    save()
    changed()
    return booking
  },

  async getBookingReview(actor, bookingId) {
    const result = await send<BookingReview>(`/api/bookings/${encodeURIComponent(bookingId)}/review`, actor)
    return result.review ?? null
  },

  async listMessages(actor, bookingId) {
    const fromBackend = await send<Message[]>(`/api/bookings/${encodeURIComponent(bookingId)}/messages`, actor)
    const fromBrowser = getDb().messages.filter((m) => m.bookingId === bookingId)
    return [...fromBrowser, ...fromBackend].sort((a, b) => Date.parse(a.sentAt) - Date.parse(b.sentAt))
  },

  async sendMessage(actor, bookingId, text) {
    if (!text.trim()) throw new ApiError(400, 'Write a message first.')
    const message = await send<Message>(`/api/bookings/${encodeURIComponent(bookingId)}/messages`, actor, {
      method: 'POST',
      body: JSON.stringify({ text }),
    })
    changed()
    return message
  },

  async sendMedia(actor, bookingId, input) {
    if (input.files.length === 0) throw new ApiError(400, 'Choose a photo or video first.')
    const message = await send<Message>(`/api/bookings/${encodeURIComponent(bookingId)}/messages/media`, actor, {
      method: 'POST',
      body: JSON.stringify(input),
    })
    changed()
    return message
  },

  async listTransactions(actor) {
    const all = await send<TransactionView[]>('/api/transactions', actor)
    // Owners see charges and refunds; sitters see their payouts.
    return all.filter((t) => (actor.role === 'SITTER' ? t.kind === 'SITTER_PAYOUT' : t.kind !== 'SITTER_PAYOUT'))
  },

  listUnavailableDates(actor) {
    return send<string[]>('/api/calendar/unavailable-dates', actor)
  },

  async setDateUnavailable(actor, date, unavailable) {
    const dates = await send<string[]>(`/api/calendar/unavailable-dates/${date}`, actor, {
      method: 'PUT',
      body: JSON.stringify({ unavailable }),
    })
    changed()
    return dates
  },

  async getMySitterProfile(actor) {
    const profile = await send<SitterProfileDraft | undefined>('/api/sitter-profile', actor)
    return profile ? draftOf(profile) : null
  },

  async saveSitterProfile(actor, profile) {
    const saved = await send<SitterProfileDraft>('/api/sitter-profile', actor, {
      method: 'PUT',
      body: JSON.stringify({
        ...profile,
        skills: profile.skills.map((skill) => skill.trim()).filter(Boolean),
      }),
    })
    changed()
    return draftOf(saved)
  },

  async getApplicantProfile(actor, sitterId) {
    const profile = await send<SitterProfileDraft | undefined>(`/api/sitter-profile/${encodeURIComponent(sitterId)}`, actor)
    return profile ? draftOf(profile) : null
  },

  async getMyApplication(actor) {
    const applications = await send<VerificationApplicationView[]>('/api/verification-applications', actor)
    return applications.sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))[0] ?? null
  },

  listApplications(actor) {
    return send<VerificationApplicationView[]>('/api/verification-applications', actor)
  },

  getApplication(actor, id) {
    return send<VerificationApplicationView>(`/api/verification-applications/${encodeURIComponent(id)}`, actor)
  },

  async submitApplication(actor, files) {
    const application = await send<VerificationApplicationView>('/api/verification-applications', actor, {
      method: 'POST',
      body: upload(files),
    })
    changed()
    return application
  },

  async applicationAction(actor, id, action, input: ApplicationActionInput = {}) {
    const application =
      action === 'RESUBMIT'
        ? await send<VerificationApplicationView>(`/api/verification-applications/${encodeURIComponent(id)}/resubmit`, actor, {
            method: 'POST',
            body: upload(input),
          })
        : await send<VerificationApplicationView>(
            `/api/verification-applications/${encodeURIComponent(id)}/${ACTION_ENDPOINTS[action]}`,
            actor,
            { method: 'POST', body: verificationBody(action, input) },
          )
    changed()
    return application
  },

  async openVerificationDocument(actor, id, kind: DocumentKind) {
    let response: Response
    try {
      response = await fetch(`/api/verification-applications/${encodeURIComponent(id)}/documents/${kind}`, {
        headers: { 'X-Pawfect-Actor': `${actor.role}:${actor.userId}` },
      })
    } catch {
      throw new ApiError(503, BACKEND_DOWN)
    }
    if (!response.ok) {
      const problem = ((await response.json().catch(() => null)) ?? {}) as Problem
      throw new ApiError(response.status, problem.detail ?? 'That document didn’t open.')
    }
    const blob = await response.blob()
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.target = '_blank'
    link.rel = 'noopener'
    link.click()
    setTimeout(() => URL.revokeObjectURL(url), 60_000)
  },

  async recordProviderResult(actor, id, passed) {
    await send(`/api/verification-applications/${encodeURIComponent(id)}/background-check/provider-result`, actor, {
      method: 'POST',
      body: JSON.stringify({ passed }),
    })
    changed()
  },

  subscribe(listener) {
    listeners.add(listener)
    const unsubscribeMock = mockSubscribe(listener)
    return () => {
      listeners.delete(listener)
      unsubscribeMock()
    }
  },
}

// Before the backend shared the demo clock, the browser's could be days ahead on its own. Start both from real
// time once, keeping the demo data.
const CLOCK_ALIGNED = 'pawfect.clockAligned.v1'
try {
  if (!localStorage.getItem(CLOCK_ALIGNED)) {
    demo.resetClock()
    localStorage.setItem(CLOCK_ALIGNED, '1')
  }
} catch {
  // Storage blocked: nothing to align.
}
void keepClockInStep()
