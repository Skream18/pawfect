import { api } from '../../api/client'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { Loader } from '../../components/Loader'
import { StatusChip } from '../../components/StatusChip'
import { money, moment, stayDates } from '../../lib/format'
import { feeEarned, KIND_LABEL, METHOD_LABEL, STATUS_TONE, sumMinor } from '../payments'

/** All money moving between owners and sitters, plus Pawfect's own earnings from service fees. */
export default function PaymentsPage() {
  const actor = useActor()
  const people = usePeople()
  const { data: bookings, error } = useApi(() => api.listBookings(actor), [actor.userId])

  if (error) return <p className="error-text">Payments didn’t load. {error.message}</p>
  if (!bookings) return <Loader label="Loading payments" />

  const hkd = (amountMinor: number) => money({ amountMinor, currency: 'HKD' })
  const rows = bookings
    .flatMap((b) => b.transactions.map((t) => ({ t, b })))
    .sort((x, y) => y.t.createdAt.localeCompare(x.t.createdAt))
  const earnings = bookings.reduce((s, b) => s + feeEarned(b), 0)
  const volume = sumMinor(rows.filter(({ t }) => t.kind === 'BOOKING_CHARGE' && t.status === 'SUCCEEDED').map(({ t }) => t.amount))

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Payments</h1>
        <p className="t-body text-stone">Every payment, refund and sitter payout on Pawfect.</p>
      </div>

      <dl className="earnings">
        <div>
          <dt className="t-small text-stone">Admin earnings (service fees)</dt>
          <dd className="earnings-figure num">{hkd(earnings)}</dd>
        </div>
        <div>
          <dt className="t-small text-stone">Paid by owners</dt>
          <dd className="earnings-figure num">{hkd(volume)}</dd>
        </div>
      </dl>

      <section className="stack" style={{ gap: 'var(--s-3)', marginTop: 'var(--s-8)' }} aria-labelledby="history">
        <h2 id="history" className="section-title">
          Payment history
        </h2>
        {rows.length === 0 ? (
          <p className="t-body text-stone">No payments yet.</p>
        ) : (
          <ul className="list panel">
            {rows.map(({ t, b }) => {
              const s = STATUS_TONE[t.status]
              return (
                <li key={t.id} className="list-row-top" style={{ padding: 'var(--s-4) var(--s-5)' }}>
                  <span className="stack" style={{ gap: 2 }}>
                    <span className="font-semibold">
                      {KIND_LABEL[t.kind]}:{' '}
                      {t.kind === 'SITTER_PAYOUT'
                        ? `to ${people.full(b.sitterId)}`
                        : `${people.full(b.ownerId)} → ${people.full(b.sitterId)}`}
                    </span>
                    <span className="t-small text-stone">
                      {b.pets}, {stayDates(b.startDate, b.endDate)}. {moment(t.createdAt)}
                      {t.method && ` · ${METHOD_LABEL[t.method] ?? t.method}`}
                      {t.kind === 'BOOKING_CHARGE' && ` · ${money(b.serviceFee)} service fee`}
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
