import type { Actor } from './errors'
import { mockApi, mockClock } from './mock/mockApi'
import type {
  ApplicationActionInput,
  BookingQuote,
  Message,
  Person,
  Review,
  SitterProfileDraft,
  SitterProfileView,
  SitterSearch,
} from './provisional'
import type {
  BookingAction,
  BookingView,
  PaymentMethod,
  TransactionView,
  VerificationAction,
  VerificationApplicationView,
} from './types'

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
  /** Owners see charges and refunds; sitters see their payouts. */
  listTransactions(actor: Actor): Promise<TransactionView[]>
  listPeople(): Promise<Person[]>

  getMySitterProfile(actor: Actor): Promise<SitterProfileDraft | null>
  saveSitterProfile(actor: Actor, profile: SitterProfileDraft): Promise<SitterProfileDraft>
  getMyApplication(actor: Actor): Promise<VerificationApplicationView | null>
  getApplication(actor: Actor, id: string): Promise<VerificationApplicationView>
  submitApplication(actor: Actor, documents: string[]): Promise<VerificationApplicationView>
  applicationAction(
    actor: Actor,
    id: string,
    action: VerificationAction,
    input?: ApplicationActionInput,
  ): Promise<VerificationApplicationView>
  listUnavailableDates(actor: Actor): Promise<string[]>
  setDateUnavailable(actor: Actor, date: string, unavailable: boolean): Promise<string[]>

  /** Called whenever data changes, so open screens can refresh. The HTTP client will poll or use a socket. */
  subscribe(listener: () => void): () => void
}

export const api: PawfectApi = mockApi

/** The server's idea of "now", for deadlines and countdowns. The demo clock can be moved forward. */
export const clock = { now: (): number => mockClock.now() }
