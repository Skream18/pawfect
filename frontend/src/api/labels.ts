import type { StatusTone } from '../components/StatusChip'
import type { PetType } from './provisional'
import type {
  BackgroundCheckStatus,
  BookingAction,
  BookingStatus,
  CancellationReason,
  DeclineReason,
  DocumentKind,
  FailureReason,
  PaymentMethod,
  PaymentSummary,
  VerificationAction,
  VerificationStatus,
} from './types'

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

export const declineReasonLabel: Record<DeclineReason, (sitter: string) => string> = {
  SITTER_DECLINED: (sitter) => `${sitter} declined this request.`,
  DATES_UNAVAILABLE: (sitter) => `${sitter} accepted another booking for these dates, so this request was declined.`,
}

export const cancellationReasonLabel: Record<CancellationReason, (owner: string, sitter: string) => string> = {
  OWNER_WITHDREW: (owner) => `${owner} withdrew the request before it was answered.`,
  OWNER_CANCELLED: (owner) => `${owner} cancelled the booking.`,
  SITTER_CANCELLED: (_owner, sitter) => `${sitter} cancelled the booking.`,
  PAYMENT_NOT_COMPLETED: () => 'It wasn’t paid by the payment deadline, so the dates were released.',
}

export const failureReasonLabel: Record<FailureReason, string> = {
  INSUFFICIENT_FUNDS: 'There weren’t enough funds for this payment.',
  CARD_DECLINED: 'The card was declined.',
  PROVIDER_UNAVAILABLE: 'The payment provider couldn’t be reached.',
}

export const paymentMethodLabel: Record<PaymentMethod, string> = {
  CARD: 'Card',
  WECHAT_PAY: 'WeChat Pay',
}

/** Button wording for each action, the same everywhere it appears. */
export const bookingActionLabel: Record<BookingAction, string> = {
  ACCEPT: 'Accept request',
  DECLINE: 'Decline',
  PAY: 'Pay for booking',
  CHECK_IN: 'Check in',
  CHECK_OUT: 'Check out',
  CANCEL: 'Cancel booking',
  SEND_MESSAGE: 'Send message',
  SEND_PHOTO_UPDATE: 'Send photo update',
  LEAVE_REVIEW: 'Leave a review',
}

export const documentKindLabel: Record<DocumentKind, string> = {
  GOVERNMENT_ID: 'Photo ID',
  PROOF_OF_ADDRESS: 'Proof of address',
}

export const verificationActionLabel: Record<VerificationAction, string> = {
  START_REVIEW: 'Start review',
  START_BACKGROUND_CHECK: 'Start background check',
  RECORD_BACKGROUND_CHECK_RESULT: 'Record background check result',
  REQUEST_REVISION: 'Request a revision',
  APPROVE: 'Approve',
  REJECT: 'Reject',
  RESUBMIT: 'Resubmit documents',
}

export const backgroundCheckLabel: Record<BackgroundCheckStatus, { label: string; tone: StatusTone }> = {
  PENDING: { label: 'Background check in progress', tone: 'pending' },
  PASSED: { label: 'Background check passed', tone: 'ok' },
  FAILED: { label: 'Background check didn’t pass', tone: 'stop' },
}

export const petTypeLabel: Record<PetType, string> = {
  DOG: 'Dogs',
  CAT: 'Cats',
  BIRD: 'Birds',
  SMALL_ANIMAL: 'Small animals',
}

export const verificationStatusLabel: Record<VerificationStatus, { label: string; tone: StatusTone }> = {
  SUBMITTED: { label: 'Submitted', tone: 'pending' },
  UNDER_REVIEW: { label: 'Under review', tone: 'pending' },
  REVISION_REQUESTED: { label: 'Changes requested', tone: 'pending' },
  APPROVED: { label: 'Verified', tone: 'ok' },
  REJECTED: { label: 'Not approved', tone: 'stop' },
}
