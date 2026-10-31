import type { BookingActionInput, BookingRequest, PawfectApi } from '../client'
import { ApiError, type Actor } from '../errors'
import { addPhotoUpdate, demo } from '../mock/mockApi'
import { firstName, getDb, now, save, subscribe as mockSubscribe, systemMessage } from '../mock/store'
import { iso } from '../mock/time'
import type { BookingQuote, Message, Review } from '../provisional'
import type { BookingAction, BookingView, TransactionView } from '../types'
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

function changed() {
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

async function send<T>(path: string, actor?: Actor, init: RequestInit = {}): Promise<T> {
  let response: Response
  try {
    response = await fetch(path, {
      ...init,
      headers: {
        ...(actor ? { 'X-Pawfect-Actor': `${actor.role}:${actor.userId}` } : {}),
        ...(init.body ? { 'Content-Type': 'application/json' } : {}),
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
  if (!sitter) throw new ApiError(404, 'This sitter isn’t available on Pawfect.')
  return sitter.nightlyRateMinor
}

/** Puts the sitter's name and the blocked nights into the backend's "not available" answer. */
function explainUnavailable(err: unknown, sitterId: string): unknown {
  if (!(err instanceof ProblemError) || err.problem.code !== 'SITTER_UNAVAILABLE') return err
  const { from, to } = err.problem
  const who = firstName(sitterId)
  const when = !from || !to ? 'for those dates' : from === to ? `on ${shortDate(from)}` : `from ${shortDate(from)} to ${shortDate(to)}`
  return new ApiError(409, `${who} isn’t available ${when}. Try different dates.`, 'SITTER_UNAVAILABLE')
}

// Booking chat (§3.4) and reviews (§3.5) still live in the browser; they're kept next to the real bookings here.

function chat(bookingId: string, fromUserId: string, text: string): Message {
  const message: Message = {
    id: `msg-${now().toString(36)}-${Math.random().toString(36).slice(2, 6)}`,
    bookingId,
    fromUserId,
    kind: 'TEXT',
    text,
    sentAt: iso(now()),
  }
  getDb().messages.push(message)
  return message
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

/**
 * The real HTTP client for booking and scheduling. Everything else (sitter search and profiles, verification,
 * direct messages, sign-in) is someone else's backend to build and stays on the mock until then.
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
    if (request.instructions?.trim()) chat(booking.id, actor.userId, request.instructions.trim())
    save()
    changed()
    return booking
  },

  async bookingAction(actor, id, action, input: BookingActionInput = {}) {
    if (action === 'LEAVE_REVIEW' && !(input.rating && input.rating >= 1 && input.rating <= 5)) {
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
      body: action === 'PAY' ? JSON.stringify({ method: input.method }) : undefined,
    })
    if (action === 'LEAVE_REVIEW') {
      const review: Review = {
        id: `rv-${now().toString(36)}`,
        bookingId: id,
        sitterId: booking.sitterId,
        ownerName: firstName(actor.userId),
        rating: input.rating!,
        comment: input.comment?.trim() || undefined,
        createdAt: iso(now()),
      }
      getDb().reviews.push(review)
    }
    announce(booking, actor, action)
    save()
    changed()
    return booking
  },

  async getBookingReview(_actor, bookingId) {
    return getDb().reviews.find((r) => r.bookingId === bookingId) ?? null
  },

  async listMessages(_actor, bookingId) {
    return getDb()
      .messages.filter((m) => m.bookingId === bookingId)
      .sort((a, b) => a.sentAt.localeCompare(b.sentAt))
  },

  async sendMessage(actor, bookingId, text) {
    if (!text.trim()) throw new ApiError(400, 'Write a message first.')
    const booking = await httpApi.getBooking(actor, bookingId)
    if (!booking.allowedActions.includes('SEND_MESSAGE')) {
      throw new ApiError(409, 'Messages are read-only now that this booking has ended.')
    }
    const message = chat(bookingId, actor.userId, text.trim())
    save()
    return message
  },

  async sendMedia(actor, bookingId, input) {
    if (input.files.length === 0) throw new ApiError(400, 'Choose a photo or video first.')
    const booking = await httpApi.getBooking(actor, bookingId)
    if (!booking.allowedActions.includes('SEND_MESSAGE')) {
      throw new ApiError(409, 'Messages are read-only now that this booking has ended.')
    }
    // Kept in the browser like the text messages. Only each file's name and size are stored, not the file.
    // Later this becomes POST /api/bookings/{id}/messages/media, which the backend already has.
    const at = now()
    const message: Message = {
      id: `msg-${at.toString(36)}-${Math.random().toString(36).slice(2, 6)}`,
      bookingId,
      fromUserId: actor.userId,
      kind: input.fileType,
      attachments: input.files,
      durationSeconds: input.fileType === 'VIDEO' ? input.durationSeconds : undefined,
      sentAt: iso(at),
    }
    getDb().messages.push(message)
    save()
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
