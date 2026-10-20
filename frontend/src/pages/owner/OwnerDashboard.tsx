import { Link } from 'react-router-dom'
import { api } from '../../api/client'
import type { BookingView } from '../../api/types'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { BookingRow } from '../../booking/BookingRow'
import { Loader } from '../../components/Loader'

const GROUPS: { title: string; test: (b: BookingView) => boolean }[] = [
  { title: 'Needs you', test: (b) => b.allowedActions.includes('PAY') || b.allowedActions.includes('LEAVE_REVIEW') },
  { title: 'Happening now', test: (b) => b.status === 'IN_PROGRESS' },
  { title: 'Waiting on the sitter', test: (b) => b.status === 'PENDING' },
  { title: 'Coming up', test: (b) => b.status === 'CONFIRMED' },
  { title: 'Past and closed', test: () => true },
]

/** Every booking the owner has, grouped by what it's waiting on. */
export default function OwnerDashboard() {
  const actor = useActor()
  const people = usePeople()
  const { data, error } = useApi(() => api.listBookings(actor), [actor.userId])

  if (error) return <p className="error-text">Your bookings didn’t load. {error.message}</p>
  if (!data) return <Loader label="Loading your bookings" />

  const placed = new Set<string>()
  const groups = GROUPS.map((g) => {
    const items = data.filter((b) => !placed.has(b.id) && g.test(b))
    items.forEach((b) => placed.add(b.id))
    return { ...g, items: g.title === 'Past and closed' ? [...items].reverse() : items }
  }).filter((g) => g.items.length > 0)

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Your bookings</h1>
        <p className="t-body text-stone">Requests, stays and everything you’ve booked before.</p>
      </div>

      {data.length === 0 ? (
        <div className="centered-state">
          <h2 className="t-h2">No bookings yet.</h2>
          <p className="t-body text-stone">Find a sitter near you and send your first request.</p>
          <Link to="/owner/search" className="btn btn-primary">
            Find a sitter
          </Link>
        </div>
      ) : (
        <div className="stack" style={{ gap: 'var(--s-8)' }}>
          {groups.map((g) => (
            <section key={g.title} aria-labelledby={`g-${g.title}`} className="stack" style={{ gap: 'var(--s-3)' }}>
              <h2 id={`g-${g.title}`} className="section-title">
                {g.title} <span className="text-stone num">{g.items.length}</span>
              </h2>
              <ul className="list panel">
                {g.items.map((b) => (
                  <li key={b.id}>
                    <BookingRow
                      booking={b}
                      to={`/owner/bookings/${b.id}`}
                      otherName={people.first(b.sitterId)}
                      title={`${b.pets} with ${people.full(b.sitterId)}`}
                    />
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </div>
      )}
    </>
  )
}
