import { Link, NavLink, useParams } from 'react-router-dom'
import { api, type Actor } from '../api/client'
import { bookingStatusLabel } from '../api/labels'
import type { BookingView } from '../api/types'
import { useApi } from '../api/useApi'
import { useActor } from '../app/useActor'
import { usePeople } from '../app/usePeople'
import { BookingChat } from '../booking/BookingChat'
import { Loader } from '../components/Loader'
import { Photo } from '../components/Photo'
import { shortDate } from '../lib/format'

function BookingRow({ b, to, actor }: { b: BookingView; to: string; actor: Actor }) {
  const people = usePeople()
  const name = people.full(actor.role === 'OWNER' ? b.sitterId : b.ownerId)
  return (
    <NavLink to={to} className="inbox-row">
      <Photo ratio="1/1" alt="" initial={name.charAt(0)} className="avatar" />
      <span className="inbox-row-body">
        <span className="inbox-row-top">
          <span className="inbox-name">{name}</span>
        </span>
        <span className="inbox-snippet t-small">
          {b.pets}, {shortDate(b.startDate)} to {shortDate(b.endDate)}. {bookingStatusLabel[b.status].label}
        </span>
      </span>
    </NavLink>
  )
}

function BookingThread({ bookingId, actor, area }: { bookingId: string; actor: Actor; area: string }) {
  const people = usePeople()
  const { data: booking, error } = useApi(() => api.getBooking(actor, bookingId), [bookingId, actor.userId])

  if (error) {
    return (
      <div className="centered-state">
        <h2 className="t-h3">This conversation isn’t available.</h2>
        <Link to={`${area}/messages`} className="link">
          Back to messages
        </Link>
      </div>
    )
  }
  if (!booking) return <Loader variant="inline" label="Loading messages" />

  const otherId = actor.role === 'OWNER' ? booking.sitterId : booking.ownerId
  return (
    <div className="stack" style={{ gap: 'var(--s-4)' }}>
      <Link to={`${area}/messages`} className="link back-link inbox-back">
        All messages
      </Link>
      <BookingChat booking={booking} actor={actor} otherName={people.first(otherId)} />
      <Link to={`${area}/bookings/${booking.id}`} className="link t-small">
        View booking
      </Link>
    </div>
  )
}

/** One conversation per booking, for both sides. */
export default function MessagesPage() {
  const actor = useActor()
  const { conversationId: bookingId } = useParams()
  const { data: bookings, error } = useApi(() => api.listBookings(actor), [actor.userId])
  const area = actor.role === 'OWNER' ? '/owner' : '/sitter'

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Messages</h1>
      </div>
      <div className="inbox" data-open={bookingId ? 'thread' : 'list'}>
        <section className="inbox-list panel" aria-label="Conversations">
          {error && <p className="error-text panel-pad">Conversations didn’t load. {error.message}</p>}
          {!bookings && !error && <Loader variant="inline" label="Loading conversations" />}
          {bookings?.length === 0 && (
            <div className="inbox-none">
              <p className="t-body">No messages yet.</p>
              <p className="t-small text-stone">
                {actor.role === 'OWNER'
                  ? 'Each booking gets its own chat. It opens once the sitter accepts and you pay.'
                  : 'Each booking gets its own chat. It opens once you accept and the owner pays.'}
              </p>
              {actor.role === 'OWNER' && (
                <Link to="/owner/search" className="link t-small">
                  Find a sitter
                </Link>
              )}
            </div>
          )}
          {bookings && bookings.length > 0 && (
            <ul className="list">
              {bookings.map((b) => (
                <li key={b.id}>
                  <BookingRow b={b} to={`${area}/messages/${b.id}`} actor={actor} />
                </li>
              ))}
            </ul>
          )}
        </section>
        <div className="inbox-thread">
          {bookingId ? (
            <BookingThread key={bookingId} bookingId={bookingId} actor={actor} area={area} />
          ) : (
            bookings &&
            bookings.length > 0 && <p className="inbox-pick t-body text-stone">Choose a conversation to read it.</p>
          )}
        </div>
      </div>
    </>
  )
}