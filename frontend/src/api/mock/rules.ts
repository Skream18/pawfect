/*
 * MOCK SERVER ONLY. A mirror of the Java booking rules (backend/.../booking/state), so the mock can fill in
 * BookingView.allowedActions. Screens never import this file: they only read allowedActions, as ADR 0001
 * requires. Delete it, don't port it, when the real backend is wired in.
 */
import { ApiError, type Actor } from '../errors'
import type { BookingQuote } from '../provisional'
import { bookingActionValues } from '../types'
import type {
  BookingAction,
  BookingStatus,
  CancellationReason,
  DeclineReason,
  Money,
  PaymentSummary,
  TransactionView,
} from '../types'
import { DAY, HOUR, addDays, daysBetween, hkMidnight } from './time'

export const SERVICE_FEE_RATE = 0.12

export interface BookingRecord {
  id: string
  ownerId: string
  sitterId: string
  pets: string
  instructions?: string
  startDate: string
  endDate: string
  nightlyRateMinor: number
  status: BookingStatus
  declineReason?: DeclineReason
  cancellationReason?: CancellationReason
  sentAt: number
  replyDeadline: number
  confirmedAt?: number
  paymentDeadline?: number
  checkedInAt?: number
  completedAt?: number
  reviewLeft: boolean
  transactions: TransactionView[]
}

export const hkd = (amountMinor: number): Money => ({ amountMinor, currency: 'HKD' })

export const stayStart = (b: BookingRecord) => hkMidnight(b.startDate)
export const stayEnd = (b: BookingRecord) => hkMidnight(addDays(b.endDate, 1))

export function quote(nightlyRateMinor: number, startDate: string, endDate: string): BookingQuote {
  const nights = daysBetween(startDate, endDate)
  const subtotal = nightlyRateMinor * nights
  const serviceFee = Math.round(subtotal * SERVICE_FEE_RATE)
  return { nights, subtotal: hkd(subtotal), serviceFee: hkd(serviceFee), total: hkd(subtotal + serviceFee) }
}

export const totalOf = (b: BookingRecord) => quote(b.nightlyRateMinor, b.startDate, b.endDate).total

const charges = (b: BookingRecord) => b.transactions.filter((t) => t.kind === 'BOOKING_CHARGE')
export const hasSucceededCharge = (b: BookingRecord) => charges(b).some((t) => t.status === 'SUCCEEDED')
export const hasChargeInFlight = (b: BookingRecord) =>
  charges(b).some((t) => t.status === 'PENDING' || t.status === 'PROCESSING')

export function overlaps(a: BookingRecord, b: BookingRecord) {
  return a.startDate < b.endDate && b.startDate < a.endDate
}

interface Context {
  booking: BookingRecord
  actor: Actor
  now: number
  calendar: BookingRecord[]
}

interface Rule {
  action: BookingAction
  role: Actor['role']
  guard?: (c: Context) => boolean
  to?: BookingStatus
}

const beforeReply = (c: Context) => c.now < c.booking.replyDeadline
const noClash = (c: Context) =>
  !c.calendar.some(
    (o) => o.id !== c.booking.id && (o.status === 'CONFIRMED' || o.status === 'IN_PROGRESS') && overlaps(o, c.booking),
  )
const beforePaymentDeadline = (c: Context) => c.now < (c.booking.paymentDeadline ?? 0)
const noChargeInFlight = (c: Context) => !hasChargeInFlight(c.booking)

const RULES: Record<BookingStatus, Rule[]> = {
  PENDING: [
    { action: 'ACCEPT', role: 'SITTER', guard: (c) => beforeReply(c) && noClash(c), to: 'CONFIRMED' },
    { action: 'DECLINE', role: 'SITTER', guard: beforeReply, to: 'DECLINED' },
    { action: 'CANCEL', role: 'OWNER', to: 'CANCELLED' },
    { action: 'SEND_MESSAGE', role: 'OWNER' },
    { action: 'SEND_MESSAGE', role: 'SITTER' },
  ],
  CONFIRMED: [
    {
      action: 'PAY',
      role: 'OWNER',
      guard: (c) => !hasSucceededCharge(c.booking) && noChargeInFlight(c) && beforePaymentDeadline(c),
    },
    {
      action: 'CHECK_IN',
      role: 'SITTER',
      guard: (c) => hasSucceededCharge(c.booking) && c.now >= stayStart(c.booking),
      to: 'IN_PROGRESS',
    },
    { action: 'CANCEL', role: 'OWNER', guard: noChargeInFlight, to: 'CANCELLED' },
    { action: 'CANCEL', role: 'SITTER', guard: noChargeInFlight, to: 'CANCELLED' },
    { action: 'SEND_MESSAGE', role: 'OWNER' },
    { action: 'SEND_MESSAGE', role: 'SITTER' },
  ],
  IN_PROGRESS: [
    { action: 'CHECK_OUT', role: 'SITTER', to: 'COMPLETED' },
    { action: 'SEND_MESSAGE', role: 'OWNER' },
    { action: 'SEND_MESSAGE', role: 'SITTER' },
    { action: 'SEND_PHOTO_UPDATE', role: 'SITTER' },
  ],
  COMPLETED: [{ action: 'LEAVE_REVIEW', role: 'OWNER', guard: (c) => !c.booking.reviewLeft }],
  DECLINED: [],
  EXPIRED: [],
  CANCELLED: [],
}

function isParty(b: BookingRecord, actor: Actor) {
  if (actor.role === 'OWNER') return actor.userId === b.ownerId
  if (actor.role === 'SITTER') return actor.userId === b.sitterId
  return false
}

function permits(rule: Rule, c: Context) {
  return rule.role === c.actor.role && isParty(c.booking, c.actor) && (rule.guard?.(c) ?? true)
}

export function allowedActions(booking: BookingRecord, actor: Actor, now: number, calendar: BookingRecord[]) {
  const c = { booking, actor, now, calendar }
  const allowed = new Set(RULES[booking.status].filter((r) => permits(r, c)).map((r) => r.action))
  return bookingActionValues.filter((a) => allowed.has(a))
}

/** Throws a 409 like the Java API when the action isn't allowed; otherwise moves to the rule's target. */
export function apply(booking: BookingRecord, actor: Actor, action: BookingAction, now: number, calendar: BookingRecord[]) {
  const c = { booking, actor, now, calendar }
  const rule = RULES[booking.status].find((r) => r.action === action && permits(r, c))
  if (!rule) throw new ApiError(409, `${action} is not allowed for ${actor.role} from ${booking.status}`)
  if (rule.to) booking.status = rule.to
}

export function paymentSummary(b: BookingRecord): PaymentSummary {
  const latest = (kind: TransactionView['kind']) =>
    b.transactions.filter((t) => t.kind === kind).sort((x, y) => y.createdAt.localeCompare(x.createdAt))[0]
  const refund = latest('REFUND')
  if (refund) {
    if (refund.status === 'SUCCEEDED') return 'REFUNDED'
    if (refund.status === 'FAILED') return 'REFUND_FAILED'
    return 'REFUND_PROCESSING'
  }
  if (hasSucceededCharge(b)) return 'PAID'
  if (b.status !== 'CONFIRMED') return 'NOT_DUE'
  const charge = latest('BOOKING_CHARGE')
  if (!charge) return 'UNPAID'
  return charge.status === 'FAILED' ? 'PAYMENT_FAILED' : 'PROCESSING'
}

export type Timeout = 'EXPIRED' | 'PAYMENT_NOT_COMPLETED' | 'AUTO_COMPLETED'

/** The scheduled job's moves (BookingTimeoutJob in Java). Returns what happened, if anything. */
export function applyTimeouts(b: BookingRecord, now: number): Timeout | null {
  if (b.status === 'PENDING' && now >= b.replyDeadline) {
    b.status = 'EXPIRED'
    return 'EXPIRED'
  }
  if (b.status === 'CONFIRMED' && now >= (b.paymentDeadline ?? Infinity) && !hasSucceededCharge(b) && !hasChargeInFlight(b)) {
    b.status = 'CANCELLED'
    b.cancellationReason = 'PAYMENT_NOT_COMPLETED'
    return 'PAYMENT_NOT_COMPLETED'
  }
  if (b.status === 'IN_PROGRESS' && now >= stayEnd(b) + 24 * HOUR) {
    b.status = 'COMPLETED'
    b.completedAt = now
    return 'AUTO_COMPLETED'
  }
  return null
}

export const replyDeadlineFor = (sentAt: number, startDate: string) => Math.min(sentAt + DAY, hkMidnight(startDate))
export const paymentDeadlineFor = (confirmedAt: number, startDate: string) =>
  Math.min(confirmedAt + DAY, hkMidnight(startDate))
