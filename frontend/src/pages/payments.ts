import type { BookingView, TransactionView } from '../api/types'

export const sumMinor = (amounts: { amountMinor: number }[]) => amounts.reduce((s, m) => s + m.amountMinor, 0)

export const KIND_LABEL: Record<TransactionView['kind'], string> = {
  BOOKING_CHARGE: 'Payment',
  REFUND: 'Refund',
  SITTER_PAYOUT: 'Sitter payout',
}

export const METHOD_LABEL: Record<string, string> = {
  CARD: 'Card',
  WECHAT_PAY: 'WeChat Pay',
}

export const STATUS_TONE: Record<TransactionView['status'], { label: string; tone: 'pending' | 'ok' | 'stop' }> = {
  PENDING: { label: 'Pending', tone: 'pending' },
  PROCESSING: { label: 'Processing', tone: 'pending' },
  SUCCEEDED: { label: 'Completed', tone: 'ok' },
  FAILED: { label: 'Failed', tone: 'stop' },
}

/** Service fee Pawfect keeps from a booking: only once the owner's charge has succeeded and wasn't refunded. */
export function feeEarned(b: BookingView): number {
  const paid = b.transactions.some((t) => t.kind === 'BOOKING_CHARGE' && t.status === 'SUCCEEDED')
  const refunded = b.transactions.some((t) => t.kind === 'REFUND' && t.status === 'SUCCEEDED')
  return paid && !refunded ? b.serviceFee.amountMinor : 0
}
