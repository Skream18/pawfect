import { ApiError, type Actor } from '../errors'
import { mockApi } from '../mock/mockApi'
import type { BookingQuote } from '../provisional'
import type { BookingAction, BookingView } from '../types'
import type { BookingActionInput, BookingRequest, PawfectApi } from '../client'

/** Paths for the booking actions the backend actually implements; the rest still run on the mock. */
const ACTION_PATHS: Partial<Record<BookingAction, string>> = {
  ACCEPT: 'accept',
  DECLINE: 'decline',
  CANCEL: 'cancel',
  PAY: 'pay',
  CHECK_IN: 'check-in',
  CHECK_OUT: 'check-out',
}

async function send<T>(path: string, actor: Actor, init: RequestInit = {}): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: {
      'X-Pawfect-Actor': `${actor.role}:${actor.userId}`,
      ...(init.body ? { 'Content-Type': 'application/json' } : {}),
      ...init.headers,
    },
  })

  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    throw new ApiError(response.status, problem?.detail ?? response.statusText)
  }
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

/**
 * The real HTTP implementation of the booking slice of {@link PawfectApi}. Everything else (messaging, sitters,
 * verification, …) is still someone else's backend to build, so `bookingAction` falls back to the mock for the
 * actions this backend doesn't own (SEND_MESSAGE, SEND_PHOTO_UPDATE, LEAVE_REVIEW).
 */
export const httpApi: Pick<PawfectApi, 'listBookings' | 'getBooking' | 'quoteBooking' | 'requestBooking' | 'bookingAction'> = {
  listBookings(actor: Actor): Promise<BookingView[]> {
    return send('/api/bookings', actor)
  },

  getBooking(actor: Actor, id: string): Promise<BookingView> {
    return send(`/api/bookings/${id}`, actor)
  },

  quoteBooking(actor: Actor, sitterId: string, startDate: string, endDate: string): Promise<BookingQuote> {
    const params = new URLSearchParams({ sitterId, startDate, endDate })
    return send(`/api/bookings/quote?${params}`, actor)
  },

  requestBooking(actor: Actor, request: BookingRequest): Promise<BookingView> {
    return send('/api/bookings', actor, {
      method: 'POST',
      body: JSON.stringify({
        sitterId: request.sitterId,
        pets: request.pets,
        startDate: request.startDate,
        endDate: request.endDate,
      }),
    })
  },

  bookingAction(actor: Actor, id: string, action: BookingAction, input?: BookingActionInput): Promise<BookingView> {
    const path = ACTION_PATHS[action]
    if (!path) return mockApi.bookingAction(actor, id, action, input)

    return send(`/api/bookings/${id}/${path}`, actor, {
      method: 'POST',
      body: action === 'PAY' ? JSON.stringify({ method: input?.method }) : undefined,
    })
  },
}
