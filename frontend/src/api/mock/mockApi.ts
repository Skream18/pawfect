import type { PawfectApi } from '../client'
import { ApiError, type Actor } from '../errors'
import { type ConversationView, DISTRICTS, type SitterProfileDraft, type SitterProfileView } from '../provisional'
import type { BookingView, TransactionView, VerificationApplicationView } from '../types'
import {
  type BookingRecord,
  allowedActions,
  apply,
  hkd,
  overlaps,
  paymentDeadlineFor,
  paymentSummary,
  quote,
  replyDeadlineFor,
} from './rules'
import type { ConversationRecord, SitterRecord } from './seed'
import {
  addPayout,
  advanceClock,
  firstName,
  getDb,
  latency,
  newTransaction,
  now,
  reset,
  runTimeouts,
  save,
  subscribe,
  systemMessage,
} from './store'
import { DAY, addDays, hkDate, iso } from './time'
import { type ApplicationRecord, allowedApplicationActions, applyApplication } from './verificationRules'

export const mockClock = { now }

const PHOTO_UPDATES = [
  { name: 'cat-dog-nose', widths: [640, 740], alt: 'A cat and a dog nose to nose', text: 'Best friends already.' },
  { name: 'hand-and-cat', widths: [640, 1200], alt: 'A ginger cat leaning into a hand, eyes closed', text: 'Chin scratches.' },
  { name: 'park-retriever', widths: [585], alt: 'A golden retriever being petted in a park', text: 'Evening walk done.' },
  { name: 'sitter-sofa', widths: [640, 678], alt: 'A dog and a cat being stroked on the sofa', text: 'Sofa time.' },
]

function visible(b: BookingRecord, actor: Actor) {
  if (actor.role === 'OWNER') return b.ownerId === actor.userId
  if (actor.role === 'SITTER') return b.sitterId === actor.userId
  return true
}

const calendarOf = (sitterId: string) => getDb().bookings.filter((b) => b.sitterId === sitterId)

function view(b: BookingRecord, actor: Actor): BookingView {
  const q = quote(b.nightlyRateMinor, b.startDate, b.endDate)
  return {
    id: b.id,
    ownerId: b.ownerId,
    sitterId: b.sitterId,
    pets: b.pets,
    startDate: b.startDate,
    endDate: b.endDate,
    nights: q.nights,
    status: b.status,
    declineReason: b.declineReason,
    cancellationReason: b.cancellationReason,
    sentAt: iso(b.sentAt),
    replyDeadline: iso(b.replyDeadline),
    paymentDeadline: b.paymentDeadline === undefined ? undefined : iso(b.paymentDeadline),
    nightlyRate: hkd(b.nightlyRateMinor),
    subtotal: q.subtotal,
    serviceFee: q.serviceFee,
    total: q.total,
    paymentSummary: paymentSummary(b),
    allowedActions: allowedActions(b, actor, now(), calendarOf(b.sitterId)),
    transactions: [...b.transactions],
  }
}

function findConversation(actor: Actor, id: string) {
  const c = getDb().conversations.find((x) => x.id === id)
  if (!c || (c.ownerId !== actor.userId && c.sitterId !== actor.userId)) throw new ApiError(404, 'No such conversation.')
  return c
}

const messagesIn = (conversationId: string) =>
  getDb()
    .directMessages.filter((m) => m.conversationId === conversationId)
    .sort((a, b) => a.sentAt.localeCompare(b.sentAt))

function conversationView(c: ConversationRecord, actor: Actor): ConversationView {
  const messages = messagesIn(c.id)
  const lastMessage = messages[messages.length - 1]
  const readAt = c.readAt[actor.userId] ?? ''
  return {
    id: c.id,
    ownerId: c.ownerId,
    sitterId: c.sitterId,
    otherUserId: c.ownerId === actor.userId ? c.sitterId : c.ownerId,
    lastMessage,
    unreadCount: messages.filter((m) => m.fromUserId !== actor.userId && m.sentAt > readAt).length,
    updatedAt: lastMessage?.sentAt ?? c.createdAt,
  }
}

/** Every read starts like the real server would after its scheduled job: with deadlines already applied. */
async function ready() {
  await latency()
  if (runTimeouts()) save()
}

function findBooking(actor: Actor, id: string) {
  const b = getDb().bookings.find((x) => x.id === id)
  if (!b || !visible(b, actor)) throw new ApiError(404, `No booking ${id}`)
  return b
}

function requireDates(startDate: string, endDate: string) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(startDate) || !/^\d{4}-\d{2}-\d{2}$/.test(endDate)) {
    throw new ApiError(400, 'Choose a start and end date.')
  }
  if (endDate <= startDate) throw new ApiError(400, 'The end date must be after the start date.')
  if (startDate <= hkDate(now())) throw new ApiError(400, 'Choose a start date from tomorrow onwards.')
}

function distanceKm(fromId: string, toId: string) {
  const a = DISTRICTS.find((d) => d.id === fromId)
  const b = DISTRICTS.find((d) => d.id === toId)
  if (!a || !b) return undefined
  const rad = (deg: number) => (deg * Math.PI) / 180
  const dLat = rad(b.lat - a.lat)
  const dLng = rad(b.lng - a.lng)
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(dLng / 2) ** 2
  return Math.round(6371 * 2 * Math.asin(Math.sqrt(h)) * 10) / 10
}

function freeOn(sitter: SitterRecord, startDate: string, endDate: string) {
  const range = { startDate, endDate } as BookingRecord
  const booked = calendarOf(sitter.id).some(
    (b) => (b.status === 'CONFIRMED' || b.status === 'IN_PROGRESS') && overlaps(b, range),
  )
  const blocked = sitter.unavailableDates.some((d) => d >= startDate && d < endDate)
  return !booked && !blocked
}

function sitterView(s: SitterRecord, distance?: number): SitterProfileView {
  const reviews = getDb()
    .reviews.filter((r) => r.sitterId === s.id && !r.removedAt)
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
  const average = reviews.reduce((sum, r) => sum + r.rating, 0) / (reviews.length || 1)
  return {
    id: s.id,
    name: s.name,
    districtId: s.districtId,
    bio: s.bio,
    skills: s.skills,
    petTypes: s.petTypes,
    nightlyRate: hkd(s.nightlyRateMinor),
    radiusKm: s.radiusKm,
    verified: s.approved,
    reviewCount: reviews.length,
    averageRating: reviews.length >= 3 ? Math.round(average * 10) / 10 : undefined,
    reviews,
    distanceKm: distance,
  }
}

function draftOf(s: SitterRecord): SitterProfileDraft {
  return {
    districtId: s.districtId,
    bio: s.bio,
    skills: s.skills,
    petTypes: s.petTypes,
    nightlyRate: hkd(s.nightlyRateMinor),
    radiusKm: s.radiusKm,
  }
}

function toRecord(p: SitterProfileDraft) {
  return {
    districtId: p.districtId,
    bio: p.bio.trim(),
    skills: p.skills.map((x) => x.trim()).filter(Boolean),
    petTypes: p.petTypes,
    nightlyRateMinor: p.nightlyRate.amountMinor,
    radiusKm: p.radiusKm,
  }
}

function profileProblems(p: SitterProfileDraft) {
  const problems: string[] = []
  if (!DISTRICTS.some((d) => d.id === p.districtId)) problems.push('Choose the district you live in.')
  if (p.bio.trim().length < 40) problems.push('Write a few sentences about yourself, at least 40 characters.')
  if (p.petTypes.length === 0) problems.push('Choose at least one kind of pet.')
  if (p.nightlyRate.amountMinor < 5_000 || p.nightlyRate.amountMinor > 200_000) {
    problems.push('Set a nightly rate between HK$ 50 and HK$ 2,000.')
  }
  if (p.radiusKm < 1 || p.radiusKm > 20) problems.push('Set a travel distance between 1 and 20 km.')
  return problems
}

function applicationView(a: ApplicationRecord, actor: Actor): VerificationApplicationView {
  return {
    ...a,
    documents: a.documents.map((fileName, index) => ({
      kind: index === 0 ? 'GOVERNMENT_ID' : 'PROOF_OF_ADDRESS',
      fileName,
      mediaType: 'application/pdf',
      sizeBytes: 1,
    })),
    backgroundChecks: a.backgroundChecks.map((c) => ({ ...c })),
    approved: a.status === 'APPROVED',
    allowedActions: allowedApplicationActions(a, actor),
  }
}

function findApplication(actor: Actor, id: string) {
  const a = getDb().applications.find((x) => x.id === id)
  if (!a || actor.role === 'OWNER' || (actor.role === 'SITTER' && a.sitterId !== actor.userId)) {
    throw new ApiError(404, `No application ${id}`)
  }
  return a
}

function findSitter(id: string) {
  const s = getDb().sitters.find((x) => x.id === id && x.approved)
  if (!s) throw new ApiError(404, 'This sitter isn’t available on Pawfect.')
  return s
}

export const mockApi: PawfectApi = {
  async listBookings(actor) {
    await ready()
    return getDb()
      .bookings.filter((b) => visible(b, actor))
      .sort((a, b) => a.startDate.localeCompare(b.startDate))
      .map((b) => view(b, actor))
  },

  async getBooking(actor, id) {
    await ready()
    return view(findBooking(actor, id), actor)
  },

  async quoteBooking(_actor, sitterId, startDate, endDate) {
    await latency()
    requireDates(startDate, endDate)
    return quote(findSitter(sitterId).nightlyRateMinor, startDate, endDate)
  },

  async requestBooking(actor, request) {
    await ready()
    if (actor.role !== 'OWNER') throw new ApiError(403, 'Only pet owners can send booking requests.')
    const sitter = findSitter(request.sitterId)
    requireDates(request.startDate, request.endDate)
    if (!request.pets.trim()) throw new ApiError(400, 'Tell the sitter which pets they’ll look after.')
    if (!freeOn(sitter, request.startDate, request.endDate)) {
      throw new ApiError(409, `${firstName(sitter.id)} isn’t free for those dates. Try different dates.`)
    }
    const sentAt = now()
    const b: BookingRecord = {
      id: `bk-${sentAt.toString(36)}`,
      ownerId: actor.userId,
      sitterId: sitter.id,
      pets: request.pets.trim(),
      instructions: request.instructions?.trim() || undefined,
      startDate: request.startDate,
      endDate: request.endDate,
      nightlyRateMinor: sitter.nightlyRateMinor,
      status: 'PENDING',
      sentAt,
      replyDeadline: replyDeadlineFor(sentAt, request.startDate),
      reviewLeft: false,
      transactions: [],
    }
    getDb().bookings.push(b)
    systemMessage(b.id, 'Request sent.')
    if (b.instructions) {
      getDb().messages.push({ id: `msg-req-${sentAt.toString(36)}`, bookingId: b.id, fromUserId: actor.userId, kind: 'TEXT', text: b.instructions, sentAt: iso(sentAt + 1) })
    }
    save()
    return view(b, actor)
  },

  async bookingAction(actor, id, action, input = {}) {
    await ready()
    const b = findBooking(actor, id)
    const at = now()
    const calendar = calendarOf(b.sitterId)
    const from = b.status
    if (action === 'SEND_MESSAGE') throw new ApiError(400, 'Send messages with sendMessage.')
    if (action === 'PAY' && !input.method) throw new ApiError(400, 'Choose a payment method.')
    if (action === 'LEAVE_REVIEW' && !(Number.isInteger(input.rating) && input.rating! >= 1 && input.rating! <= 5)) {
      throw new ApiError(400, 'Choose a rating from 1 to 5 stars.')
    }
    apply(b, actor, action, at, calendar)
    const sitter = firstName(b.sitterId)
    const owner = firstName(b.ownerId)

    switch (action) {
      case 'ACCEPT': {
        b.confirmedAt = at
        b.paymentDeadline = paymentDeadlineFor(at, b.startDate)
        systemMessage(b.id, `${sitter} accepted. Pay by the deadline to keep the dates.`)
        for (const other of calendar) {
          if (other.id !== b.id && other.status === 'PENDING' && overlaps(other, b)) {
            other.status = 'DECLINED'
            other.declineReason = 'DATES_UNAVAILABLE'
            systemMessage(other.id, `${sitter} accepted another booking for these dates, so this request was declined.`)
          }
        }
        break
      }
      case 'DECLINE':
        b.declineReason = 'SITTER_DECLINED'
        systemMessage(b.id, `${sitter} declined this request.`)
        break
      case 'CANCEL': {
        b.cancellationReason =
          from === 'PENDING' ? 'OWNER_WITHDREW' : actor.role === 'OWNER' ? 'OWNER_CANCELLED' : 'SITTER_CANCELLED'
        const who = actor.role === 'OWNER' ? owner : sitter
        const charge = b.transactions.find((t) => t.kind === 'BOOKING_CHARGE' && t.status === 'SUCCEEDED')
        if (charge) {
          newTransaction(b, 'REFUND', charge.amount.amountMinor, 'PROCESSING', { method: charge.method })
          systemMessage(b.id, `${who} cancelled this booking. A full refund is on its way to the original payment method.`)
        } else {
          systemMessage(b.id, from === 'PENDING' ? `${who} withdrew this request.` : `${who} cancelled this booking.`)
        }
        break
      }
      case 'PAY': {
        const succeed = getDb().paymentOutcome === 'SUCCEED'
        newTransaction(b, 'BOOKING_CHARGE', quote(b.nightlyRateMinor, b.startDate, b.endDate).total.amountMinor,
          succeed ? 'SUCCEEDED' : 'FAILED', { method: input.method, failureReason: succeed ? undefined : 'INSUFFICIENT_FUNDS' })
        const how = input.method === 'CARD' ? 'by card' : 'with WeChat Pay'
        systemMessage(b.id, succeed ? `Paid ${how}.` : 'Payment failed: insufficient funds. Nothing was charged.')
        break
      }
      case 'CHECK_IN':
        b.checkedInAt = at
        systemMessage(b.id, `${sitter} checked in.`)
        break
      case 'CHECK_OUT':
        b.completedAt = at
        addPayout(b)
        systemMessage(b.id, `${sitter} checked out. The stay is complete.`)
        break
      case 'SEND_PHOTO_UPDATE':
        addPhotoUpdate(b.id, b.sitterId)
        break
      case 'LEAVE_REVIEW':
        b.reviewLeft = true
        getDb().reviews.push({
          id: `rv-${at.toString(36)}`,
          bookingId: b.id,
          sitterId: b.sitterId,
          ownerName: owner,
          rating: input.rating!,
          comment: input.comment?.trim() || undefined,
          createdAt: iso(at),
        })
        break
    }
    save()
    return view(b, actor)
  },

  async sendMedia() {
    throw new ApiError(501, 'Photos and videos need the backend running.')
  },

  async getBookingReview(actor, bookingId) {
    await latency()
    findBooking(actor, bookingId)
    return getDb().reviews.find((r) => r.bookingId === bookingId) ?? null
  },

  async listSitters(_actor, search) {
    await ready()
    if (search.startDate && search.endDate) requireDates(search.startDate, search.endDate)
    return getDb()
      .sitters.filter((s) => s.approved && !getDb().moderation?.suspendedIds.includes(s.id))
      .filter((s) => !search.petType || s.petTypes.includes(search.petType))
      .filter((s) => !(search.startDate && search.endDate) || freeOn(s, search.startDate, search.endDate))
      .map((s) => ({ s, distance: search.districtId ? distanceKm(search.districtId, s.districtId) : undefined }))
      .filter(({ s, distance }) => distance === undefined || distance <= s.radiusKm)
      .map(({ s, distance }) => sitterView(s, distance))
      .sort((a, b) => Math.round(a.distanceKm ?? 0) - Math.round(b.distanceKm ?? 0) || (b.averageRating ?? 0) - (a.averageRating ?? 0))
  },

  async getSitter(_actor, id) {
    await latency()
    return sitterView(findSitter(id))
  },

  async listMessages(actor, bookingId) {
    await ready()
    findBooking(actor, bookingId)
    return getDb()
      .messages.filter((m) => m.bookingId === bookingId)
      .sort((a, b) => a.sentAt.localeCompare(b.sentAt))
  },

  async sendMessage(actor, bookingId, text) {
    await ready()
    const b = findBooking(actor, bookingId)
    if (!allowedActions(b, actor, now(), calendarOf(b.sitterId)).includes('SEND_MESSAGE')) {
      throw new ApiError(409, 'Messages are read-only now that this booking has ended.')
    }
    if (!text.trim()) throw new ApiError(400, 'Write a message first.')
    const message = { id: `msg-${now().toString(36)}`, bookingId, fromUserId: actor.userId, kind: 'TEXT' as const, text: text.trim(), sentAt: iso(now()) }
    getDb().messages.push(message)
    save()
    return message
  },

  async listConversations(actor) {
    await latency()
    if (actor.role === 'ADMIN') return []
    return getDb()
      .conversations.filter((c) => (actor.role === 'OWNER' ? c.ownerId : c.sitterId) === actor.userId)
      .map((c) => conversationView(c, actor))
      // A conversation someone opened but never wrote in stays out of both inboxes.
      .filter((c) => c.lastMessage)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
  },

  async startConversation(actor, otherUserId) {
    await latency()
    const db = getDb()
    let ownerId: string
    let sitterId: string
    if (actor.role === 'OWNER') {
      if (!db.sitters.some((s) => s.id === otherUserId && s.approved)) throw new ApiError(404, 'This sitter isn’t available.')
      ownerId = actor.userId
      sitterId = otherUserId
    } else if (actor.role === 'SITTER') {
      ownerId = otherUserId
      sitterId = actor.userId
      const known =
        db.bookings.some((b) => b.ownerId === ownerId && b.sitterId === sitterId) ||
        db.conversations.some((c) => c.ownerId === ownerId && c.sitterId === sitterId)
      if (!known) throw new ApiError(403, 'You can message an owner once they’ve written to you or sent a booking request.')
    } else {
      throw new ApiError(403, 'Only owners and sitters have messages.')
    }
    let c = db.conversations.find((x) => x.ownerId === ownerId && x.sitterId === sitterId)
    if (!c) {
      c = { id: `dm-${now().toString(36)}`, ownerId, sitterId, createdAt: iso(now()), readAt: {} }
      db.conversations.push(c)
      save()
    }
    return conversationView(c, actor)
  },

  async getConversation(actor, conversationId) {
    await latency()
    return conversationView(findConversation(actor, conversationId), actor)
  },

  async listDirectMessages(actor, conversationId) {
    await latency()
    findConversation(actor, conversationId)
    return messagesIn(conversationId)
  },

  async sendDirectMessage(actor, conversationId, text) {
    await latency()
    const c = findConversation(actor, conversationId)
    const body = text.trim()
    if (!body) throw new ApiError(400, 'Write a message first.')
    if (body.length > 2000) throw new ApiError(400, 'Keep messages under 2,000 characters.')
    const sentAt = iso(now())
    const message = { id: `dmm-${now().toString(36)}-${Math.random().toString(36).slice(2, 6)}`, conversationId, fromUserId: actor.userId, text: body, sentAt }
    getDb().directMessages.push(message)
    c.readAt[actor.userId] = sentAt
    save()
    return message
  },

  async markConversationRead(actor, conversationId) {
    const c = findConversation(actor, conversationId)
    const latest = messagesIn(conversationId).filter((m) => m.fromUserId !== actor.userId).pop()
    // Only saves when something changes; saving notifies every open screen, which would call this again.
    if (!latest || (c.readAt[actor.userId] ?? '') >= latest.sentAt) return
    c.readAt[actor.userId] = latest.sentAt
    save()
  },

  async listTransactions(actor) {
    await ready()
    const mine = (t: TransactionView) => (actor.role === 'SITTER' ? t.kind === 'SITTER_PAYOUT' : t.kind !== 'SITTER_PAYOUT')
    return getDb()
      .bookings.filter((b) => visible(b, actor))
      .flatMap((b) => b.transactions.filter(mine))
      .sort((a: TransactionView, b: TransactionView) => b.createdAt.localeCompare(a.createdAt))
  },

  async listPeople() {
    return getDb().people
  },

  async getMySitterProfile(actor) {
    await latency()
    const s = getDb().sitters.find((x) => x.id === actor.userId)
    return s && actor.role === 'SITTER' && s.bio ? draftOf(s) : null
  },

  async saveSitterProfile(actor, profile) {
    await latency()
    if (actor.role !== 'SITTER') throw new ApiError(403, 'Only sitters have a sitter profile.')
    const problems = profileProblems(profile)
    if (problems.length) throw new ApiError(400, problems[0])
    const db = getDb()
    let s = db.sitters.find((x) => x.id === actor.userId)
    if (!s) {
      const name = db.people.find((p) => p.id === actor.userId)?.name ?? actor.userId
      s = { id: actor.userId, name, approved: false, unavailableDates: [], ...toRecord(profile) }
      db.sitters.push(s)
    } else {
      Object.assign(s, toRecord(profile))
    }
    save()
    return draftOf(s)
  },

  async getMyApplication(actor) {
    await latency()
    const a = getDb()
      .applications.filter((x) => x.sitterId === actor.userId)
      .sort((x, y) => y.submittedAt.localeCompare(x.submittedAt))[0]
    return a ? applicationView(a, actor) : null
  },

  async getApplication(actor, id) {
    await latency()
    return applicationView(findApplication(actor, id), actor)
  },

  async listApplications(actor) {
    await latency()
    if (actor.role !== 'ADMIN') throw new ApiError(403, 'Only admins can see the verification queue.')
    return getDb()
      .applications.slice()
      .sort((a, b) => a.submittedAt.localeCompare(b.submittedAt))
      .map((a) => applicationView(a, actor))
  },

  async getApplicantProfile(actor, sitterId) {
    await latency()
    if (actor.role !== 'ADMIN' && actor.userId !== sitterId) throw new ApiError(403, 'You can’t see this profile.')
    const s = getDb().sitters.find((x) => x.id === sitterId)
    return s && s.bio ? draftOf(s) : null
  },

  async submitApplication(actor, files) {
    await latency()
    const documents = [files.governmentId?.name, files.proofOfAddress?.name].filter((name): name is string => !!name)
    if (actor.role !== 'SITTER') throw new ApiError(403, 'Only sitters can apply.')
    const db = getDb()
    const sitter = db.sitters.find((x) => x.id === actor.userId)
    if (!sitter || !sitter.bio) throw new ApiError(409, 'Complete your sitter profile before you submit documents.')
    if (db.applications.some((x) => x.sitterId === actor.userId && x.status !== 'REJECTED')) {
      throw new ApiError(409, 'You already have an application.')
    }
    if (documents.length < 2) throw new ApiError(400, 'Upload both your photo ID and proof of address.')
    const a: ApplicationRecord = {
      id: `va-${actor.userId}-${now().toString(36)}`,
      sitterId: actor.userId,
      status: 'SUBMITTED',
      documents,
      submittedAt: iso(now()),
      backgroundChecks: [],
    }
    db.applications.push(a)
    save()
    return applicationView(a, actor)
  },

  async applicationAction(actor, id, action, input = {}) {
    await latency()
    const a = findApplication(actor, id)
    if (action === 'REQUEST_REVISION' && !input.note?.trim()) throw new ApiError(400, 'A revision request needs a note for the sitter.')
    if (action === 'REJECT' && !input.reason?.trim()) throw new ApiError(400, 'A rejection needs a reason for the sitter.')
    const replacements = [input.governmentId?.name, input.proofOfAddress?.name].filter((name): name is string => !!name)
    if (action === 'RESUBMIT' && replacements.length === 0 && !input.documents?.length) {
      throw new ApiError(400, 'Upload at least one document to resubmit.')
    }
    applyApplication(a, actor, action)
    const at = iso(now())
    switch (action) {
      case 'START_REVIEW':
        a.claimedBy = actor.userId
        break
      case 'START_BACKGROUND_CHECK':
        a.backgroundChecks.push({ id: `bg-${now().toString(36)}`, method: input.method ?? 'MANUAL', status: 'PENDING', startedAt: at })
        break
      case 'RECORD_BACKGROUND_CHECK_RESULT': {
        const check = a.backgroundChecks[a.backgroundChecks.length - 1]
        check.status = input.passed ? 'PASSED' : 'FAILED'
        check.completedAt = at
        break
      }
      case 'REQUEST_REVISION':
        a.revisionNote = input.note!.trim()
        a.revisionDeadline = input.deadline
        break
      case 'APPROVE': {
        a.decidedAt = at
        const sitter = getDb().sitters.find((x) => x.id === a.sitterId)
        if (sitter) sitter.approved = true
        break
      }
      case 'REJECT':
        a.rejectionReason = input.reason!.trim()
        a.reapplyAfter = input.reapplyAfter
        a.decidedAt = at
        break
      case 'RESUBMIT':
        if (input.governmentId) a.documents[0] = input.governmentId.name
        if (input.proofOfAddress) a.documents[1] = input.proofOfAddress.name
        if (!input.governmentId && !input.proofOfAddress) a.documents.push(...input.documents!)
        a.submittedAt = at
        a.claimedBy = undefined
        break
    }
    save()
    return applicationView(a, actor)
  },

  async listUnavailableDates(actor) {
    await latency()
    return [...(getDb().sitters.find((x) => x.id === actor.userId)?.unavailableDates ?? [])].sort()
  },

  async openVerificationDocument() {
    throw new ApiError(404, 'That file is only stored after you upload it to the server.')
  },

  async recordProviderResult(_actor, applicationId, passed) {
    await latency()
    const a = getDb().applications.find((x) => x.id === applicationId)
    const check = a?.backgroundChecks[a.backgroundChecks.length - 1]
    if (!check || check.status !== 'PENDING' || check.method !== 'PROVIDER') {
      throw new ApiError(409, 'There is no provider check waiting for a result')
    }
    check.status = passed ? 'PASSED' : 'FAILED'
    check.completedAt = iso(now())
    save()
  },

  async setDateUnavailable(actor, date, unavailable) {
    await latency()
    const s = getDb().sitters.find((x) => x.id === actor.userId)
    if (!s || actor.role !== 'SITTER') throw new ApiError(403, 'Only sitters have a calendar.')
    if (date <= hkDate(now())) throw new ApiError(400, 'Past days can’t be changed.')
    const range = { startDate: date, endDate: addDays(date, 1) } as BookingRecord
    if (calendarOf(s.id).some((b) => (b.status === 'CONFIRMED' || b.status === 'IN_PROGRESS') && overlaps(b, range))) {
      throw new ApiError(409, 'That day is booked. Cancel the booking first if you can’t do it.')
    }
    s.unavailableDates = unavailable ? [...new Set([...s.unavailableDates, date])] : s.unavailableDates.filter((d) => d !== date)
    save()
    return [...s.unavailableDates].sort()
  },

  subscribe,
}

/** Adds the next sample photo update to a booking's chat. Shared with the HTTP client until §3.4 has a backend. */
export function addPhotoUpdate(bookingId: string, sitterId: string) {
  const db = getDb()
  const photo = PHOTO_UPDATES[db.photoCursor++ % PHOTO_UPDATES.length]
  const at = now()
  db.messages.push({
    id: `msg-photo-${at.toString(36)}`,
    bookingId,
    fromUserId: sitterId,
    kind: 'PHOTO',
    text: photo.text,
    media: { name: photo.name, widths: photo.widths, alt: photo.alt },
    sentAt: iso(at),
  })
  save()
}

/** Temporary demo controls. Only the demo bar and demo panels use these; delete with the mock. */
export const demo = {
  reset,
  /** Puts the demo clock back to real time, keeping all the demo data. */
  resetClock() {
    getDb().clockOffsetMs = 0
    save()
  },
  advance: advanceClock,
  /** Moves the clock forward to the given moment (never backwards). */
  advanceTo: (moment: number) => advanceClock(moment - now()),
  aheadByMs: () => getDb().clockOffsetMs,
  paymentOutcome: () => getDb().paymentOutcome,
  setPaymentOutcome(outcome: 'SUCCEED' | 'INSUFFICIENT_FUNDS') {
    getDb().paymentOutcome = outcome
    save()
  },
  stayStartOf: (bookingId: string) => {
    const b = getDb().bookings.find((x) => x.id === bookingId)
    return b ? Date.parse(`${b.startDate}T09:00:00+08:00`) : now()
  },
  stayEndOf: (bookingId: string) => {
    const b = getDb().bookings.find((x) => x.id === bookingId)
    return b ? Date.parse(`${addDays(b.endDate, 1)}T00:00:00+08:00`) + DAY + 60_000 : now()
  },
  /** Stands in for the background-check provider calling back (recordProviderResult in Java). */
  providerResult(applicationId: string, passed: boolean) {
    const a = getDb().applications.find((x) => x.id === applicationId)
    const check = a?.backgroundChecks[a.backgroundChecks.length - 1]
    if (!check || check.status !== 'PENDING' || check.method !== 'PROVIDER') return
    check.status = passed ? 'PASSED' : 'FAILED'
    check.completedAt = iso(now())
    save()
  },
}
