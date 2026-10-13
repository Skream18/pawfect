import { useState } from 'react'
import { api, clock, demoClock, type Actor } from '../api/client'
import { bookingActionLabel } from '../api/labels'
import { DAY, addDays } from '../api/mock/time'
import type { BookingAction, BookingView } from '../api/types'
import { useApi } from '../api/useApi'

const stayStart = (b: BookingView) => Date.parse(`${b.startDate}T09:00:00+08:00`)
const dayAfterStay = (b: BookingView) => Date.parse(`${addDays(b.endDate, 1)}T00:00:00+08:00`) + DAY + 60_000

// TEMPORARY: lets one person drive the other side of a booking in the demo. Delete with the mock server.
export function DemoPanel({ booking, actor, otherName }: { booking: BookingView; actor: Actor; otherName: string }) {
  const other: Actor =
    actor.role === 'OWNER' ? { role: 'SITTER', userId: booking.sitterId } : { role: 'OWNER', userId: booking.ownerId }
  const { data: theirs } = useApi(() => api.getBooking(other, booking.id), [booking.id, other.userId])
  const [error, setError] = useState<string | null>(null)

  const act = async (action: BookingAction) => {
    setError(null)
    try {
      await api.bookingAction(other, booking.id, action, action === 'PAY' ? { method: 'CARD' } : { rating: 5, comment: 'Simulated review.' })
    } catch (err) {
      setError((err as Error).message)
    }
  }

  const actions = theirs?.allowedActions.filter((a) => a !== 'SEND_MESSAGE') ?? []
  const ended = ['COMPLETED', 'DECLINED', 'EXPIRED', 'CANCELLED'].includes(booking.status)
  const beforeStay = booking.status === 'CONFIRMED' && clock.now() < Date.parse(`${booking.startDate}T00:00:00+08:00`)

  return (
    <aside className="demo-panel" aria-label="Demo controls for this booking">
      <p className="t-small">
        <span className="demo-tag">Demo</span> {otherName} isn’t real. Act for them here, or move the clock, to see this booking change.
      </p>
      {actions.length > 0 ? (
        <div className="demo-panel-actions t-small">
          {actions.map((a) => (
            <button key={a} type="button" className="text-button link" onClick={() => act(a)}>
              {otherName}: {bookingActionLabel[a].toLowerCase()}
            </button>
          ))}
        </div>
      ) : (
        <p className="t-small text-stone">{otherName} has nothing to do on this booking right now.</p>
      )}
      {!ended && (
        <div className="demo-panel-actions t-small">
          <button type="button" className="text-button link" onClick={() => demoClock.advance(DAY)}>
            Skip 24 hours
          </button>
          {beforeStay && (
            <button type="button" className="text-button link" onClick={() => demoClock.advanceTo(stayStart(booking))}>
              Skip to the first day of the stay
            </button>
          )}
          {booking.status === 'IN_PROGRESS' && (
            <button type="button" className="text-button link" onClick={() => demoClock.advanceTo(dayAfterStay(booking))}>
              Skip to a day after the stay
            </button>
          )}
        </div>
      )}
      {error && <p className="error-text">{error}</p>}
      <p className="t-micro text-stone">Moving the clock affects every booking in the demo.</p>
    </aside>
  )
}
