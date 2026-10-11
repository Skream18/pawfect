import type { Actor } from './errors'
import { mockApi, mockClock } from './mock/mockApi'
import type { BookingQuote, Message, Person, Review, SitterProfileView, SitterSearch } from './provisional'
import type { BookingAction, BookingView, PaymentMethod, TransactionView } from './types'

export { ApiError, type Actor } from './errors'

export interface BookingRequest {
  sitterId: string
  pets: string
  startDate: string
  endDate: string
  instructions?: string
}

export interface BookingActionInput {
  method?: PaymentMethod
  rating?: number
  comment?: string
}

/**
 * Everything the screens need from the backend. The mock implements it today; an HTTP client that sends
 * X-Pawfect-Actor (then real auth) replaces it, and no screen changes.
 */
export interface PawfectApi {
  listBookings(actor: Actor): Promise<BookingView[]>
  getBooking(actor: Actor, id: string): Promise<BookingView>
  quoteBooking(actor: Actor, sitterId: string, startDate: string, endDate: string): Promise<BookingQuote>
  requestBooking(actor: Actor, request: BookingRequest): Promise<BookingView>
  bookingAction(actor: Actor, id: string, action: BookingAction, input?: BookingActionInput): Promise<BookingView>
  getBookingReview(actor: Actor, bookingId: string): Promise<Review | null>
  listSitters(actor: Actor, search: SitterSearch): Promise<SitterProfileView[]>
  getSitter(actor: Actor, id: string): Promise<SitterProfileView>
  listMessages(actor: Actor, bookingId: string): Promise<Message[]>
  sendMessage(actor: Actor, bookingId: string, text: string): Promise<Message>
  listTransactions(actor: Actor): Promise<TransactionView[]>
  listPeople(): Promise<Person[]>
  /** Called whenever data changes, so open screens can refresh. The HTTP client will poll or use a socket. */
  subscribe(listener: () => void): () => void
}

export const api: PawfectApi = mockApi

/** The server's idea of "now", for deadlines and countdowns. The demo clock can be moved forward. */
export const clock = { now: (): number => mockClock.now() }
