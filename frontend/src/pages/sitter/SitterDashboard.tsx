import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, clock } from '../../api/client'
import { bookingStatusLabel } from '../../api/labels'
import type { BookingAction, BookingView } from '../../api/types'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { BookingRow } from '../../booking/BookingRow'
import { Button } from '../../components/Button'
import { Loader } from '../../components/Loader'
import { StatusChip } from '../../components/StatusChip'
import { money, moment, nightsLabel, relative, stayDates } from '../../lib/format'

const overlaps = (a: BookingView, b: BookingView) => a.startDate < b.endDate && b.startDate < a.endDate

function RequestCard({ booking, others }: { booking: BookingView; others: BookingView[] }) {
  const actor = useActor()
  const people = usePeople()
  const [pending, setPending] = useState<BookingAction | null>(null)
  const [error, setError] = useState<string | null>(null)
  const clashes = others.filter((o) => o.id !== booking.id && overlaps(o, booking))

  const run = async (action: BookingAction) => {
    setPending(action)
    setError(null)
    try {
      await api.bookingAction(actor, booking.id, action)
    } catch (err) {
      setError((err as Error).message)
      setPending(null)
    }
  }

  return (
    <li className="request-card">
      <div className="list-row-top">
        <Link to={`/sitter/bookings/${booking.id}`} className="list-row-title link">
          {booking.pets} for {people.full(booking.ownerId)}
        </Link>
        <StatusChip tone="pending">{bookingStatusLabel.PENDING.label}</StatusChip>
      </div>
      <p className="t-small text-stone">
        {stayDates(booking.startDate, booking.endDate)}, {nightsLabel(booking.nights)}. You’d earn {money(booking.subtotal)}.
      </p>
      <p className="t-small">
        Reply by {moment(booking.replyDeadline)}, {relative(booking.replyDeadline, clock.now())}.
      </p>
      {clashes.length > 0 && booking.allowedActions.includes('ACCEPT') && (
        <p className="t-small text-stone">
          Accepting also declines {clashes.map((c) => `${people.first(c.ownerId)}’s request`).join(' and ')} for overlapping dates.
        </p>
      )}
      {!booking.allowedActions.includes('ACCEPT') && booking.allowedActions.includes('DECLINE') && (
        <p className="t-small text-stone">You’re already booked for some of these dates, so you can only decline.</p>
      )}
      {error && <p className="error-text">{error}</p>}
      <div className="row-actions">
        {booking.allowedActions.includes('ACCEPT') && (
          <Button variant="quiet" onClick={() => run('ACCEPT')} disabled={pending !== null}>
            {pending === 'ACCEPT' ? 'Accepting…' : 'Accept request'}
          </Button>
        )}
        {booking.allowedActions.includes('DECLINE') && (
          <button type="button" className="text-button link t-small" onClick={() => run('DECLINE')} disabled={pending !== null}>
            {pending === 'DECLINE' ? 'Declining…' : 'Decline'}
          </button>
        )}
        <Link to={`/sitter/bookings/${booking.id}`} className="link t-small">
          Read the request
        </Link>
      </div>
    </li>
  )
}

const GROUPS: { title: string; test: (b: BookingView) => boolean }[] = [
  { title: 'Happening now', test: (b) => b.status === 'IN_PROGRESS' },
  { title: 'Waiting for the owner to pay', test: (b) => b.status === 'CONFIRMED' && b.paymentSummary !== 'PAID' },
  { title: 'Coming up', test: (b) => b.status === 'CONFIRMED' },
  { title: 'Past and closed', test: () => true },
]

/** Respond to Booking Request (§3.3.3) plus everything else on the sitter's plate. */
export default function SitterDashboard() {
  const actor = useActor()
  const people = usePeople()
  const { data, error } = useApi(() => api.listBookings(actor), [actor.userId])

  if (error) return <p className="error-text">Your requests didn’t load. {error.message}</p>
  if (!data) return <Loader label="Loading your requests" />

  const requests = data.filter((b) => b.status === 'PENDING')
  const rest = data.filter((b) => b.status !== 'PENDING')
  const placed = new Set<string>()
  const groups = GROUPS.map((g) => {
    const items = rest.filter((b) => !placed.has(b.id) && g.test(b))
    items.forEach((b) => placed.add(b.id))
    return { ...g, items: g.title === 'Past and closed' ? [...items].reverse() : items }
  }).filter((g) => g.items.length > 0)

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Requests and stays</h1>
        <p className="t-body text-stone">Reply to new requests within 24 hours, or they expire.</p>
      </div>

      <div className="stack" style={{ gap: 'var(--s-8)' }}>
        <section aria-labelledby="new-requests" className="stack" style={{ gap: 'var(--s-3)' }}>
          <h2 id="new-requests" className="section-title">
            New requests <span className="text-stone num">{requests.length}</span>
          </h2>
          {requests.length > 0 ? (
            <ul className="list panel">
              {requests.map((b) => (
                <RequestCard key={b.id} booking={b} others={requests} />
              ))}
            </ul>
          ) : (
            <p className="t-body text-stone">
              No new requests. Keep your{' '}
              <Link to="/sitter/calendar" className="link-inline">
                calendar
              </Link>{' '}
              up to date so owners can see when you’re free.
            </p>
          )}
        </section>

        {groups.map((g) => (
          <section key={g.title} aria-labelledby={`s-${g.title}`} className="stack" style={{ gap: 'var(--s-3)' }}>
            <h2 id={`s-${g.title}`} className="section-title">
              {g.title} <span className="text-stone num">{g.items.length}</span>
            </h2>
            <ul className="list panel">
              {g.items.map((b) => (
                <li key={b.id}>
                  <BookingRow
                    booking={b}
                    to={`/sitter/bookings/${b.id}`}
                    otherName={people.first(b.ownerId)}
                    title={`${b.pets} for ${people.full(b.ownerId)}`}
                  />
                </li>
              ))}
            </ul>
          </section>
        ))}
      </div>
    </>
  )
}
