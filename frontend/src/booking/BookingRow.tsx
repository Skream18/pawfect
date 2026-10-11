import { Link } from 'react-router-dom'
import { clock } from '../api/client'
import { bookingStatusLabel, paymentSummaryLabel } from '../api/labels'
import type { BookingView } from '../api/types'
import { Photo } from '../components/Photo'
import { StatusChip } from '../components/StatusChip'
import { moment, nightsLabel, relative, stayDates } from '../lib/format'

interface Props {
  booking: BookingView
  to: string
  /** The other party's name: the sitter for owners, the owner for sitters. */
  otherName: string
  title: string
}

/** The one line that says what this booking is waiting on, if anything. */
function hint(b: BookingView, otherName: string) {
  const now = clock.now()
  if (b.allowedActions.includes('PAY') && b.paymentDeadline) return `Pay by ${moment(b.paymentDeadline)}, ${relative(b.paymentDeadline, now)}`
  if (b.allowedActions.includes('LEAVE_REVIEW')) return `How was the stay? Leave a review for ${otherName}.`
  if (b.allowedActions.includes('ACCEPT')) return `Reply by ${moment(b.replyDeadline)}, ${relative(b.replyDeadline, now)}`
  if (b.status === 'PENDING') return `${otherName} has until ${moment(b.replyDeadline)} to reply`
  return null
}

export function BookingRow({ booking, to, otherName, title }: Props) {
  const status = bookingStatusLabel[booking.status]
  const payment = paymentSummaryLabel[booking.paymentSummary]
  const showPayment = payment && (booking.status === 'CONFIRMED' || booking.paymentSummary.startsWith('REFUND'))
  const next = hint(booking, otherName)

  return (
    <Link to={to} className="list-row">
      <Photo ratio="1/1" alt="" initial={otherName.charAt(0)} className="avatar" />
      <span className="list-row-body">
        <span className="list-row-top">
          <span className="list-row-title">{title}</span>
          <span className="chips">
            <StatusChip tone={status.tone}>{status.label}</StatusChip>
            {showPayment && <StatusChip tone={payment.tone}>{payment.label}</StatusChip>}
          </span>
        </span>
        <span className="t-small text-stone num">
          {stayDates(booking.startDate, booking.endDate)}, {nightsLabel(booking.nights)}
        </span>
        {next && <span className="t-small">{next}</span>}
      </span>
    </Link>
  )
}
