import { bookingStatusLabel } from '../api/labels'
import type { BookingView } from '../api/types'
import { StopIcon } from '../components/icons'

const STEPS = ['Request sent', 'Confirmed', 'Checked in', 'Completed']

/** How far along the happy path the booking got before it ended or reached where it is now. */
function reached(b: BookingView) {
  switch (b.status) {
    case 'CONFIRMED':
      return 1
    case 'IN_PROGRESS':
      return 2
    case 'COMPLETED':
      return 3
    case 'CANCELLED':
      return b.paymentDeadline ? 1 : 0
    default:
      return 0
  }
}

export function BookingTimeline({ booking }: { booking: BookingView }) {
  const step = reached(booking)
  const ended = booking.status === 'DECLINED' || booking.status === 'EXPIRED' || booking.status === 'CANCELLED'
  const shown = ended ? STEPS.slice(0, step + 1) : STEPS

  return (
    <ol className="timeline" aria-label="Booking progress">
      {shown.map((label, i) => {
        const state = i < step || (ended && i === step) ? 'done' : i === step ? 'current' : 'upcoming'
        return (
          <li key={label} className="timeline-step" data-state={state} aria-current={state === 'current' ? 'step' : undefined}>
            <span className="timeline-num num">{i + 1}</span>
            <span className="timeline-label t-small">{label}</span>
          </li>
        )
      })}
      {ended && (
        <li className="timeline-step" data-state="ended" aria-current="step" style={{ gridColumn: `span ${3 - step}` }}>
          <span className="timeline-num">
            <StopIcon size={20} />
          </span>
          <span className="timeline-label t-small">{bookingStatusLabel[booking.status].label}</span>
        </li>
      )}
    </ol>
  )
}
