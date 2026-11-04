/*
 * MOVE TO JAVA. These types have no Java counterpart yet, so they live here while the app runs on mock data.
 * When the backend grows them, add them to the Spring model, regenerate schema.ts, re-export from types.ts,
 * and delete each one from this file:
 *   [ ] PetType, SitterProfileView (profile endpoint; averageRating computed server-side, hidden under 3 reviews)
 *   [ ] Review (Submit Review, §3.5.1)
 *   [ ] Message, MessageKind (booking-scoped chat, §3.4)
 *   [ ] ConversationView, DirectMessage (owner and sitter direct messages, outside any one booking)
 *   [ ] District (service area; distance sorting for search, §2.4.3)
 *   [ ] Person (display names for user ids)
 *   [ ] BookingQuote (price preview before sending a request)
 *   [ ] BookingView.instructions: special requirements (§3.3.2); the mock sends them as the owner's first message
 *   [ ] SitterProfileDraft (Create/Update Sitter Profile, §3.2.1)
 *   [ ] ApplicationActionInput (inputs for VerificationAction: note, deadline, reason, documents, check result)
 *   [ ] Unavailable dates on the sitter's calendar (§2.4.3)
 */
import type { Money } from './types'

export type PetType = 'DOG' | 'CAT' | 'BIRD' | 'SMALL_ANIMAL'

export interface District {
  id: string
  name: string
  lat: number
  lng: number
}

/** Districts Pawfect serves, with centroids for distance sorting. */
export const DISTRICTS: District[] = [
  { id: 'tai-hang', name: 'Tai Hang', lat: 22.278, lng: 114.191 },
  { id: 'causeway-bay', name: 'Causeway Bay', lat: 22.28, lng: 114.184 },
  { id: 'wan-chai', name: 'Wan Chai', lat: 22.277, lng: 114.173 },
  { id: 'north-point', name: 'North Point', lat: 22.291, lng: 114.2 },
  { id: 'sai-ying-pun', name: 'Sai Ying Pun', lat: 22.286, lng: 114.142 },
  { id: 'kennedy-town', name: 'Kennedy Town', lat: 22.281, lng: 114.128 },
  { id: 'tsim-sha-tsui', name: 'Tsim Sha Tsui', lat: 22.297, lng: 114.172 },
  { id: 'mong-kok', name: 'Mong Kok', lat: 22.319, lng: 114.169 },
  { id: 'kowloon-city', name: 'Kowloon City', lat: 22.328, lng: 114.191 },
  { id: 'sha-tin', name: 'Sha Tin', lat: 22.383, lng: 114.188 },
  { id: 'tseung-kwan-o', name: 'Tseung Kwan O', lat: 22.307, lng: 114.26 },
  { id: 'sai-kung', name: 'Sai Kung', lat: 22.381, lng: 114.27 },
]

export interface Person {
  id: string
  name: string
}

export interface Review {
  /** Moderated reviews stay linked to the booking and cannot be resubmitted. */
  removedAt?: string
  id: string
  bookingId: string
  sitterId: string
  ownerName: string
  /** 1 to 5 */
  rating: number
  comment?: string
  createdAt: string
}

export interface SitterProfileView {
  id: string
  name: string
  districtId: string
  bio: string
  skills: string[]
  petTypes: PetType[]
  nightlyRate: Money
  radiusKm: number
  /** Shown to owners as "Verified"; only approved sitters are returned to owners at all. */
  verified: boolean
  reviewCount: number
  /** Absent until the sitter has at least three reviews. */
  averageRating?: number
  reviews: Review[]
  /** Present when the search was given a district. */
  distanceKm?: number
}

export interface SitterSearch {
  petType?: PetType
  startDate?: string
  endDate?: string
  districtId?: string
}

export type MessageKind = 'TEXT' | 'PHOTO' | 'VIDEO' | 'SYSTEM'

export interface Message {
  id: string
  bookingId: string
  /** Absent for system messages. */
  fromUserId?: string
  kind: MessageKind
  text?: string
  media?: { name: string; widths: number[]; alt: string; durationSeconds?: number }
  /** Photo and video messages from the backend. Only each file's name and size are kept; the file isn't stored. */
  attachments?: { fileUrl: string; fileSizeKb: number }[]
  durationSeconds?: number
  sentAt: string
}

/**
 * A direct-message thread between one owner and one sitter, from the point of view of the person asking.
 * Owners start them from a sitter's profile; sitters can reply, or write to owners they've had a booking with.
 */
export interface ConversationView {
  id: string
  ownerId: string
  sitterId: string
  /** Whoever isn't the person asking. */
  otherUserId: string
  lastMessage?: DirectMessage
  /** Messages from the other person sent after the asker last read the thread. */
  unreadCount: number
  /** When the last message was sent, or when the conversation was started. */
  updatedAt: string
}

export interface DirectMessage {
  automaticReview?: boolean
  readAt?: string
  id: string
  conversationId: string
  fromUserId: string
  text: string
  sentAt: string
}

/** A sitter's own profile, including before they're approved. */
export interface SitterProfileDraft {
  districtId: string
  bio: string
  skills: string[]
  petTypes: PetType[]
  nightlyRate: Money
  radiusKm: number
}

/** The two files Submit Verification Documents sends. A resubmit may include only the one being replaced. */
export interface VerificationUpload {
  governmentId?: File
  proofOfAddress?: File
}

export interface ApplicationActionInput extends VerificationUpload {
  documents?: string[]
  method?: 'MANUAL' | 'PROVIDER'
  passed?: boolean
  note?: string
  /** yyyy-mm-dd */
  deadline?: string
  reason?: string
  /** yyyy-mm-dd */
  reapplyAfter?: string
}

export interface BookingQuote {
  nights: number
  subtotal: Money
  serviceFee: Money
  total: Money
}
