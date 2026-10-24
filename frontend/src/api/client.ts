import type { Actor } from './errors'
import { assertActive } from '../moderation/mock'
import { httpApi, demoClock as httpDemoClock } from './http/httpApi'
import { demo, mockApi, mockClock } from './mock/mockApi'
import type {
  ApplicationActionInput,
  BookingQuote,
  ConversationView,
  DirectMessage,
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
  /** Direct messages between owners and sitters, newest conversation first. */
  listConversations(actor: Actor): Promise<ConversationView[]>
  /** Opens the conversation with another person, starting it if there isn't one yet. */
  startConversation(actor: Actor, otherUserId: string): Promise<ConversationView>
  getConversation(actor: Actor, conversationId: string): Promise<ConversationView>
  listDirectMessages(actor: Actor, conversationId: string): Promise<DirectMessage[]>
  sendDirectMessage(actor: Actor, conversationId: string, text: string): Promise<DirectMessage>
  /** Marks everything the other person has sent so far as read. */
  markConversationRead(actor: Actor, conversationId: string): Promise<void>
  /** Owners see charges and refunds; sitters see their payouts. */
  listTransactions(actor: Actor): Promise<TransactionView[]>
  listPeople(): Promise<Person[]>

  getMySitterProfile(actor: Actor): Promise<SitterProfileDraft | null>
  saveSitterProfile(actor: Actor, profile: SitterProfileDraft): Promise<SitterProfileDraft>
  getMyApplication(actor: Actor): Promise<VerificationApplicationView | null>
  /** Admins only: every application, for the verification queue (Verify Sitter Application, §3.2.3). */
  listApplications(actor: Actor): Promise<VerificationApplicationView[]>
  /** The applicant's profile, for the sitter themself or a reviewing admin. */
  getApplicantProfile(actor: Actor, sitterId: string): Promise<SitterProfileDraft | null>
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

/**
 * Bookings, the sitter's calendar and transactions use the real backend; everything else (sitter search and
 * profiles, verification, direct messages) is still someone else's backend to build and stays on the mock.
 */
export const mockMode = import.meta.env.VITE_API_MODE === 'mock'
const activeMockApi = new Proxy(mockApi, {
  get(target, key, receiver) {
    const method = Reflect.get(target, key, receiver)
    if (typeof method !== 'function' || key === 'subscribe') return method
    return async (...args: unknown[]) => {
      const actor = args[0] as Actor | undefined
      if (actor?.userId) assertActive(actor)
      return method(...args)
    }
  },
})
export const api: PawfectApi = mockMode ? activeMockApi : { ...mockApi, ...httpApi }

export const demoClock = mockMode ? demo : httpDemoClock

/** The server's idea of "now", for deadlines and countdowns. The demo clock moves it, in the browser and backend alike. */
export const clock = { now: (): number => mockClock.now() }
