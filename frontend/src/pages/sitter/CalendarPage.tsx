import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, clock } from '../../api/client'
import type { BookingView } from '../../api/types'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { Loader } from '../../components/Loader'
import { longDate } from '../../lib/format'

const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

const iso = (d: Date) => d.toISOString().slice(0, 10)
const hkToday = () => new Date(clock.now() + 8 * 3_600_000).toISOString().slice(0, 10)

/** Every date in a month, padded to whole Monday-first weeks (null for padding). */
function monthGrid(year: number, month: number) {
  const first = new Date(Date.UTC(year, month, 1))
  const days = new Date(Date.UTC(year, month + 1, 0)).getUTCDate()
  const lead = (first.getUTCDay() + 6) % 7
  const cells: (string | null)[] = Array(lead).fill(null)
  for (let d = 1; d <= days; d++) cells.push(iso(new Date(Date.UTC(year, month, d))))
  while (cells.length % 7) cells.push(null)
  return cells
}

/** The nights a booking covers: from the start date up to, not including, the end date. */
const covers = (b: BookingView, date: string) => b.startDate <= date && date < b.endDate

/** The sitter's availability (§2.4.3): booked nights come from accepted bookings; the rest they control. */
export default function CalendarPage() {
  const actor = useActor()
  const people = usePeople()
  const { data, error } = useApi(async () => {
    const [bookings, unavailable] = await Promise.all([api.listBookings(actor), api.listUnavailableDates(actor)])
    return { bookings, unavailable }
  }, [actor.userId])
  const today = hkToday()
  const [cursor, setCursor] = useState(() => ({ year: Number(today.slice(0, 4)), month: Number(today.slice(5, 7)) - 1 }))
  const [busy, setBusy] = useState<string | null>(null)
  const [toggleError, setToggleError] = useState<string | null>(null)

  if (error) return <p className="error-text">Your calendar didn’t load. {error.message}</p>
  if (!data) return <Loader label="Loading your calendar" />

  const booked = data.bookings.filter((b) => b.status === 'CONFIRMED' || b.status === 'IN_PROGRESS')
  const requested = data.bookings.filter((b) => b.status === 'PENDING')
  const unavailable = new Set(data.unavailable)
  const title = new Intl.DateTimeFormat('en-GB', { month: 'long', year: 'numeric', timeZone: 'UTC' }).format(
    new Date(Date.UTC(cursor.year, cursor.month, 1)),
  )

  const move = (delta: number) =>
    setCursor(({ year, month }) => {
      const m = month + delta
      return { year: year + Math.floor(m / 12), month: ((m % 12) + 12) % 12 }
    })

  const toggle = async (date: string) => {
    setBusy(date)
    setToggleError(null)
    try {
      await api.setDateUnavailable(actor, date, !unavailable.has(date))
    } catch (err) {
      setToggleError((err as Error).message)
    } finally {
      setBusy(null)
    }
  }

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Calendar</h1>
        <p className="t-body text-stone">Choose a free day to mark it unavailable. Owners can’t request days you’ve blocked.</p>
      </div>

      <div className="calendar-head">
        <h2 className="t-h2" aria-live="polite">
          {title}
        </h2>
        <div className="row-actions">
          <button type="button" className="btn btn-quiet" onClick={() => move(-1)} aria-label="Previous month">
            Previous
          </button>
          <button type="button" className="btn btn-quiet" onClick={() => move(1)} aria-label="Next month">
            Next
          </button>
        </div>
      </div>
      {toggleError && <p className="error-text">{toggleError}</p>}

      <div className="calendar" role="grid" aria-label={title}>
        <div className="calendar-row" role="row">
          {WEEKDAYS.map((d) => (
            <div key={d} role="columnheader" className="calendar-weekday t-small text-stone">
              {d}
            </div>
          ))}
        </div>
        {Array.from({ length: monthGrid(cursor.year, cursor.month).length / 7 }, (_, w) => (
          <div key={w} className="calendar-row" role="row">
            {monthGrid(cursor.year, cursor.month)
              .slice(w * 7, w * 7 + 7)
              .map((date, i) => {
                if (!date) return <div key={`pad-${i}`} role="gridcell" className="calendar-day calendar-pad" />
                const stay = booked.find((b) => covers(b, date))
                const asked = requested.filter((b) => covers(b, date))
                const blocked = unavailable.has(date)
                const past = date <= today
                const day = Number(date.slice(8))
                if (stay) {
                  return (
                    <div key={date} role="gridcell" className="calendar-day" data-kind="booked">
                      <span className="calendar-num num">{day}</span>
                      <Link to={`/sitter/bookings/${stay.id}`} className="calendar-label link t-micro">
                        {stay.pets.split(' ')[0]}, {people.first(stay.ownerId)}
                      </Link>
                    </div>
                  )
                }
                return (
                  <div key={date} role="gridcell" className="calendar-day" data-kind={blocked ? 'blocked' : asked.length ? 'requested' : 'free'} data-past={past || undefined}>
                    <button
                      type="button"
                      className="calendar-toggle"
                      disabled={past || busy !== null}
                      aria-pressed={blocked}
                      aria-label={`${longDate(date)}: ${blocked ? 'unavailable, choose to make it free' : 'free, choose to mark unavailable'}`}
                      onClick={() => toggle(date)}
                    >
                      <span className="calendar-num num">{day}</span>
                      <span className="calendar-label t-micro">
                        {busy === date ? 'Saving…' : blocked ? 'Unavailable' : asked.length ? `${asked.length} request${asked.length > 1 ? 's' : ''}` : ''}
                      </span>
                    </button>
                  </div>
                )
              })}
          </div>
        ))}
      </div>

      <ul className="calendar-legend t-small" aria-label="Key">
        <li data-kind="booked">Booked</li>
        <li data-kind="requested">Requested, not yet accepted</li>
        <li data-kind="blocked">Unavailable</li>
      </ul>
    </>
  )
}
