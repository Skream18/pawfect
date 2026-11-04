import { PAWFECT_THREAD, noticeConversation, noticeMessages, markNoticesRead, REVIEW_THREAD_PREFIX, withReviewConversations, reviewMessages } from '../messages/pawfectInbox'
import { loadAccountStatus } from './accountStatus'
import { changed } from './http/httpApi'
import type { Summary } from './schema'
import type { Actor } from './errors'
import { httpApi, send } from './http/httpApi'
import { mockApi, mockClock } from './mock/mockApi'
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
  VerificationUpload,
} from './provisional'
import type {
  BookingAction,
  BookingView,
  DocumentKind,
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
  sendMedia(actor: Actor, bookingId: string, input: MediaMessageInput): Promise<Message>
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
  submitApplication(actor: Actor, files: VerificationUpload): Promise<VerificationApplicationView>
  /** Opens a stored document in a new tab. */
  openVerificationDocument(actor: Actor, applicationId: string, kind: DocumentKind): Promise<void>
  /** Demo stand-in for the background-check provider calling back. */
  recordProviderResult(actor: Actor, applicationId: string, passed: boolean): Promise<void>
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

export interface MediaMessageInput {
  fileType: 'PHOTO' | 'VIDEO'
  files: { fileUrl: string; fileSizeKb: number }[]
  durationSeconds?: number
}

/**
 * Bookings, the sitter's calendar, transactions, sitter profiles and verification use the real backend.
 * Sitter search and direct messages stay on the mock.
 */
async function liveSitter(actor: Actor, id: string) {
  const profile = await mockApi.getSitter(actor, id)
  const summary = await send<Summary>(`/api/sitters/${encodeURIComponent(id)}/reviews`, actor)
  return { ...profile, ...summary, averageRating: summary.averageRating ?? undefined }
}
export const api: PawfectApi = {
  ...mockApi, ...httpApi,
  async listConversations(actor) {
    const [threads, account] = await Promise.all([mockApi.listConversations(actor), loadAccountStatus(actor)])
    const updates = noticeConversation(actor, account.notices)
    return [...withReviewConversations(actor,account.suspended ? [] : threads,account.notices), ...(updates ? [updates] : [])].sort((a,b) => b.updatedAt.localeCompare(a.updatedAt))
  },
  async getConversation(actor, id) {
    const account=await loadAccountStatus(actor)
    if (id.startsWith(REVIEW_THREAD_PREFIX)) {
      const thread=withReviewConversations(actor,[],account.notices).find(c => c.id===id)
      if (!thread) throw new Error('Review conversation not available.')
      return thread
    }
    if (id !== PAWFECT_THREAD) {
      if (account.suspended) throw new Error('Your account is suspended. Read Pawfect messages for details.')
      return mockApi.getConversation(actor,id)
    }
    const conversation = noticeConversation(actor, account.notices)
    if (!conversation) throw new Error('No Pawfect updates yet.')
    return conversation
  },
  async listDirectMessages(actor, id) {
    const account=await loadAccountStatus(actor)
    if (id===PAWFECT_THREAD) return noticeMessages(account.notices)
    const thread=await api.getConversation(actor,id)
    const chat=id.startsWith(REVIEW_THREAD_PREFIX) ? [] : await mockApi.listDirectMessages(actor,id)
    return [...chat,...reviewMessages(actor,thread.ownerId,id,account.notices,thread.sitterId)].sort((a,b) => a.sentAt.localeCompare(b.sentAt))
  },
  async markConversationRead(actor, id) {
    const account=await loadAccountStatus(actor)
    if (id===PAWFECT_THREAD) {
      if (await markNoticesRead(actor,account.notices.filter(n => !n.reviewId))) changed()
      return
    }
    const thread=await api.getConversation(actor,id)
    if (!id.startsWith(REVIEW_THREAD_PREFIX)) await mockApi.markConversationRead(actor,id)
    if (await markNoticesRead(actor,account.notices.filter(n => n.reviewId && n.senderUserId===thread.ownerId && n.userId===thread.sitterId))) changed()
  },
  async sendDirectMessage(actor, id, text) {
    if (id === PAWFECT_THREAD || id.startsWith(REVIEW_THREAD_PREFIX)) throw new Error('Pawfect notifications are read-only.')
    if ((await loadAccountStatus(actor)).suspended) throw new Error('Your account is suspended.')
    return mockApi.sendDirectMessage(actor, id, text)
  },
  async getSitter(actor, id) {
    const sitter = await liveSitter(actor, id)
    if (sitter.suspended) throw new Error('This sitter is currently unavailable.')
    return sitter
  },
  async listSitters(actor, search) {
    const matches = await mockApi.listSitters(actor, search)
    const profiles = await Promise.all(matches.map(sitter => liveSitter(actor, sitter.id)))
    return profiles.filter(sitter => !sitter.suspended).sort((a,b) => Math.round(a.distanceKm ?? 0) - Math.round(b.distanceKm ?? 0) || (b.averageRating ?? 0) - (a.averageRating ?? 0))
  },
}

export { demoClock } from './http/httpApi'

/** The server's idea of "now", for deadlines and countdowns. The demo clock moves it, in the browser and backend alike. */
export const clock = { now: (): number => mockClock.now() }
