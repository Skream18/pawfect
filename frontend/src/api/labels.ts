import type { StatusTone } from '../components/StatusChip'
import type { BookingStatus, PaymentSummary, VerificationStatus } from './types'

// Display copy only. Keyed by the generated unions, so a status added or removed in Java breaks the build here.
export const bookingStatusLabel: Record<BookingStatus, { label: string; tone: StatusTone }> = {
  PENDING: { label: 'Awaiting reply', tone: 'pending' },
  CONFIRMED: { label: 'Confirmed', tone: 'ok' },
  IN_PROGRESS: { label: 'In progress', tone: 'active' },
  COMPLETED: { label: 'Completed', tone: 'done' },
  DECLINED: { label: 'Declined', tone: 'stop' },
  EXPIRED: { label: 'Expired', tone: 'stop' },
  CANCELLED: { label: 'Cancelled', tone: 'stop' },
}

export const paymentSummaryLabel: Record<PaymentSummary, { label: string; tone: StatusTone } | null> = {
  NOT_DUE: null,
  UNPAID: { label: 'Not paid yet', tone: 'pending' },
  PROCESSING: { label: 'Processing', tone: 'pending' },
  PAYMENT_FAILED: { label: 'Payment failed', tone: 'stop' },
  PAID: { label: 'Paid', tone: 'ok' },
  REFUND_PROCESSING: { label: 'Refund processing', tone: 'pending' },
  REFUND_FAILED: { label: 'Refund failed', tone: 'stop' },
  REFUNDED: { label: 'Refunded', tone: 'refunded' },
}

export const verificationStatusLabel: Record<VerificationStatus, { label: string; tone: StatusTone }> = {
  SUBMITTED: { label: 'Submitted', tone: 'pending' },
  UNDER_REVIEW: { label: 'Under review', tone: 'pending' },
  REVISION_REQUESTED: { label: 'Changes requested', tone: 'pending' },
  APPROVED: { label: 'Verified', tone: 'ok' },
  REJECTED: { label: 'Not approved', tone: 'stop' },
}
