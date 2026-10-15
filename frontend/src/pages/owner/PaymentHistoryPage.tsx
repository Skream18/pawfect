import { Link } from 'react-router-dom'
import { api } from '../../api/client'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { Loader } from '../../components/Loader'
import { StatusChip } from '../../components/StatusChip'
import { money, moment, stayDates } from '../../lib/format'
import { KIND_LABEL, METHOD_LABEL, STATUS_TONE, sumMinor } from '../payments'

/** Everything the owner has paid or been refunded. */
export default function PaymentHistoryPage() {
  const actor = useActor()
  const people = usePeople()
  const { data, error } = useApi(async () => {
    const [transactions, bookings] = await Promise.all([api.listTransactions(actor), api.listBookings(actor)])
    return { transactions, bookings }
  }, [actor.userId])

  if (error) return <p className="error-text">Your payments didn’t load. {error.message}</p>
  if (!data) return <Loader label="Loading your payments" />

  const hkd = (amountMinor: number) => money({ amountMinor, currency: 'HKD' })
  const done = (kind: string) => data.transactions.filter((t) => t.kind === kind && t.status === 'SUCCEEDED').map((t) => t.amount)
  const paid = sumMinor(done('BOOKING_CHARGE'))
  const refunded = sumMinor(done('REFUND'))
  const bookingOf = (id: string) => data.bookings.find((b) => b.id === id)

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Payment history</h1>
        <p className="t-body text-stone">Every payment and refund for your stays.</p>
      </div>

      <dl className="earnings">
        <div>
          <dt className="t-small text-stone">Total paid</dt>
          <dd className="earnings-figure num">{hkd(paid)}</dd>
        </div>
        <div>
          <dt className="t-small text-stone">Refunded</dt>
          <dd className="earnings-figure num">{hkd(refunded)}</dd>
        </div>
        <div>
          <dt className="t-small text-stone">Net spent</dt>
          <dd className="earnings-figure num">{hkd(paid - refunded)}</dd>
        </div>
      </dl>

      <section className="stack" style={{ gap: 'var(--s-3)', marginTop: 'var(--s-8)' }} aria-labelledby="history">
        <h2 id="history" className="section-title">
          Transactions
        </h2>
        {data.transactions.length === 0 ? (
          <p className="t-body text-stone">No payments yet. They’ll show up here once you pay for a stay.</p>
        ) : (
          <ul className="list panel">
            {data.transactions.map((t) => {
              const b = bookingOf(t.bookingId)
              const s = STATUS_TONE[t.status]
              return (
                <li key={t.id} className="list-row-top" style={{ padding: 'var(--s-4) var(--s-5)' }}>
                  <span className="stack" style={{ gap: 2 }}>
                    {b ? (
                      <Link to={`/owner/bookings/${b.id}`} className="link font-semibold">
                        {KIND_LABEL[t.kind]}: {b.pets} with {people.full(b.sitterId)}
                      </Link>
                    ) : (
                      <span className="font-semibold">
                        {KIND_LABEL[t.kind]}: stay {t.bookingId}
                      </span>
                    )}
                    <span className="t-small text-stone">
                      {b && `${stayDates(b.startDate, b.endDate)}. `}
                      {moment(t.createdAt)}
                      {t.method && ` · ${METHOD_LABEL[t.method] ?? t.method}`}
                      {b && t.kind === 'BOOKING_CHARGE' && ` · includes ${money(b.serviceFee)} service fee`}
                    </span>
                  </span>
                  <span className="chips">
                    <span className="num">
                      {t.kind === 'REFUND' ? '+' : '−'}
                      {money(t.amount)}
                    </span>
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
