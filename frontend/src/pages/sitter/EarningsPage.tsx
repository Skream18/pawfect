import { Link } from 'react-router-dom'
import { api } from '../../api/client'
import type { Money, TransactionView } from '../../api/types'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { Loader } from '../../components/Loader'
import { StatusChip } from '../../components/StatusChip'
import { money, moment, stayDates } from '../../lib/format'

const sum = (amounts: Money[]): Money => ({ amountMinor: amounts.reduce((s, m) => s + m.amountMinor, 0), currency: 'HKD' })
const statusLabel: Record<TransactionView['status'], { label: string; tone: 'pending' | 'ok' | 'stop' }> = {
  PENDING: { label: 'On its way', tone: 'pending' },
  PROCESSING: { label: 'On its way', tone: 'pending' },
  SUCCEEDED: { label: 'Paid out', tone: 'ok' },
  FAILED: { label: 'Failed', tone: 'stop' },
}

/** Earnings and payout history (View Transaction History, §3.6.6). */
export default function EarningsPage() {
  const actor = useActor()
  const people = usePeople()
  const { data, error } = useApi(async () => {
    const [payouts, bookings] = await Promise.all([api.listTransactions(actor), api.listBookings(actor)])
    return { payouts, bookings }
  }, [actor.userId])

  if (error) return <p className="error-text">Your earnings didn’t load. {error.message}</p>
  if (!data) return <Loader label="Loading your earnings" />

  const paidOut = sum(data.payouts.filter((t) => t.status === 'SUCCEEDED').map((t) => t.amount))
  const onItsWay = sum(data.payouts.filter((t) => t.status === 'PENDING' || t.status === 'PROCESSING').map((t) => t.amount))
  const ahead = sum(
    data.bookings.filter((b) => (b.status === 'CONFIRMED' && b.paymentSummary === 'PAID') || b.status === 'IN_PROGRESS').map((b) => b.subtotal),
  )
  const bookingOf = (id: string) => data.bookings.find((b) => b.id === id)

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Earnings</h1>
        <p className="t-body text-stone">Each stay is paid into your bank account after you check out.</p>
      </div>

      <dl className="earnings">
        <div>
          <dt className="t-small text-stone">Paid out</dt>
          <dd className="earnings-figure num">{money(paidOut)}</dd>
        </div>
        <div>
          <dt className="t-small text-stone">On its way to your bank</dt>
          <dd className="earnings-figure num">{money(onItsWay)}</dd>
        </div>
        <div>
          <dt className="t-small text-stone">From stays booked and paid</dt>
          <dd className="earnings-figure num">{money(ahead)}</dd>
        </div>
      </dl>

      <section className="stack" style={{ gap: 'var(--s-3)', marginTop: 'var(--s-8)' }} aria-labelledby="history">
        <h2 id="history" className="section-title">
          Payout history
        </h2>
        {data.payouts.length === 0 ? (
          <p className="t-body text-stone">No payouts yet. You’re paid after your first completed stay.</p>
        ) : (
          <ul className="list panel">
            {data.payouts.map((t) => {
              const b = bookingOf(t.bookingId)
              const s = statusLabel[t.status]
              return (
                <li key={t.id} className="list-row-top" style={{ padding: 'var(--s-4) var(--s-5)' }}>
                  <span className="stack" style={{ gap: 2 }}>
                    {b ? (
                      <Link to={`/sitter/bookings/${b.id}`} className="link font-semibold">
                        {b.pets} for {people.full(b.ownerId)}
                      </Link>
                    ) : (
                      <span className="font-semibold">Stay {t.bookingId}</span>
                    )}
                    <span className="t-small text-stone">
                      {b && `${stayDates(b.startDate, b.endDate)}. `}
                      {moment(t.createdAt)}
                    </span>
                  </span>
                  <span className="chips">
                    <span className="num">{money(t.amount)}</span>
                    <StatusChip tone={s.tone}>{s.label}</StatusChip>
                  </span>
                </li>
              )
            })}
          </ul>
        )}
      </section>
    </>
  )
}
