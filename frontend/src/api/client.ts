import { PAWFECT_THREAD, noticeConversation, noticeMessages, markNoticesRead, REVIEW_THREAD_PREFIX, withReviewConversations, reviewMessages } from '../messages/pawfectInbox'
import { loadAccountStatus } from './accountStatus'
import { changed } from './http/httpApi'
import type { Summary } from './schema'
import type { Actor } from './errors'
import { httpApi, rememberRate, send } from './http/httpApi'
import { mockApi, mockClock } from './mock/mockApi'
import { DISTRICTS } from './provisional'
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
interface Listing {
  id: string
  name: string
  districtId: string
  bio: string
  skills: string[]
  petTypes: SitterProfileView['petTypes']
  nightlyRate: { amountMinor: number; currency: string }
  radiusKm: number
}

/** Sitters who signed up and were approved: they exist on the backend, not in the browser's built-in sample people. */
async function approvedListings(actor: Actor, search?: SitterSearch): Promise<Listing[]> {
  const dates = search?.startDate && search.endDate ? `?startDate=${search.startDate}&endDate=${search.endDate}` : ''
  try {
    return await send<Listing[]>(`/api/sitters${dates}`, actor)
  } catch {
    return []
  }
}

async function profileOf(actor: Actor, listing: Listing, distanceKm?: number): Promise<SitterProfileView & { suspended: boolean }> {
  const people = await mockApi.listPeople().catch(() => [] as Person[])
  rememberRate(listing.id, listing.nightlyRate.amountMinor)
  const summary = await send<Summary>(`/api/sitters/${encodeURIComponent(listing.id)}/reviews`, actor)
  return {
    id: listing.id,
    // The backend only knows a browser sign-up by its id, so use the name this browser has for it.
    name: listing.name === listing.id ? (people.find((p) => p.id === listing.id)?.name ?? listing.name) : listing.name, districtId: listing.districtId, bio: listing.bio, skills: listing.skills,
    petTypes: listing.petTypes, nightlyRate: listing.nightlyRate as SitterProfileView['nightlyRate'],
    radiusKm: listing.radiusKm, verified: true, distanceKm, ...summary,
    averageRating: summary.averageRating ?? undefined,
  } as SitterProfileView & { suspended: boolean }
}

function kmBetween(fromId: string, toId: string) {
  const a = DISTRICTS.find((d) => d.id === fromId)
  const b = DISTRICTS.find((d) => d.id === toId)
  if (!a || !b) return undefined
  const rad = (deg: number) => (deg * Math.PI) / 180
  const h = Math.sin(rad(b.lat - a.lat) / 2) ** 2 + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(rad(b.lng - a.lng) / 2) ** 2
  return Math.round(6371 * 2 * Math.asin(Math.sqrt(h)) * 10) / 10
}

async function liveSitter(actor: Actor, id: string) {
  let profile: SitterProfileView
  try {
    profile = await mockApi.getSitter(actor, id)
  } catch (error) {
    const listings = await approvedListings(actor)
    const listing = listings.find((l) => l.id === id)
    if (!listing) throw error
    profile = await profileOf(actor, listing)
  }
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
    const [matches, listings] = await Promise.all([mockApi.listSitters(actor, search), approvedListings(actor, search)])
    const known = new Set(matches.map((sitter) => sitter.id))
    const extra = listings
      .filter((l) => !known.has(l.id))
      .filter((l) => !search.petType || l.petTypes.includes(search.petType))
      .map((l) => ({ l, distance: search.districtId ? kmBetween(search.districtId, l.districtId) : undefined }))
      .filter(({ l, distance }) => distance === undefined || distance <= l.radiusKm)
    const added = await Promise.all(extra.map(({ l, distance }) => profileOf(actor, l, distance)))
    const profiles = await Promise.all(matches.map(sitter => liveSitter(actor, sitter.id)))
    return [...profiles, ...added].filter(sitter => !sitter.suspended).sort((a,b) => Math.round(a.distanceKm ?? 0) - Math.round(b.distanceKm ?? 0) || (b.averageRating ?? 0) - (a.averageRating ?? 0))
  },
}

export { demoClock } from './http/httpApi'

/** The server's idea of "now", for deadlines and countdowns. The demo clock moves it, in the browser and backend alike. */
export const clock = { now: (): number => mockClock.now() }
