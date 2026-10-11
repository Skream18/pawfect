import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, clock } from '../../api/client'
import { failureReasonLabel } from '../../api/labels'
import { demo } from '../../api/mock/mockApi'
import type { PaymentMethod } from '../../api/types'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { Button } from '../../components/Button'
import { Loader } from '../../components/Loader'
import { StatusChip } from '../../components/StatusChip'
import { longDate, money, moment, nightsLabel, relative, stayDates } from '../../lib/format'

const METHODS: { id: PaymentMethod; label: string; detail: string }[] = [
  { id: 'CARD', label: 'Card', detail: 'Visa, Mastercard or UnionPay' },
  { id: 'WECHAT_PAY', label: 'WeChat Pay', detail: 'Confirm the payment in WeChat' },
]

/** Pay for booking (§3.6.1 to §3.6.3). A mock: nothing is collected, charged or sent anywhere. */
export default function PayPage() {
  const { id = '' } = useParams()
  const actor = useActor()
  const people = usePeople()
  const { data: b, error } = useApi(() => api.getBooking(actor, id), [id, actor.userId])
  const [method, setMethod] = useState<PaymentMethod>('CARD')
  const [outcome, setOutcome] = useState(demo.paymentOutcome())
  const [paying, setPaying] = useState(false)
  const [result, setResult] = useState<'PAID' | 'FAILED' | null>(null)
  const [payError, setPayError] = useState<string | null>(null)

  if (error) return <p className="error-text">This booking didn’t load. {error.message}</p>
  if (!b) return <Loader label="Loading the payment" />

  const sitter = people.first(b.sitterId)
  const back = (
    <Link to={`/owner/bookings/${id}`} className="link back-link">
      Back to the booking
    </Link>
  )

  if (result === 'PAID') {
    return (
      <div className="centered-state pay-column">
        <StatusChip tone="ok">Paid</StatusChip>
        <h1 className="t-h1">Payment received</h1>
        <p className="t-body">
          {money(b.total)} for {b.pets}’s stay with {sitter}. {sitter} can check in from {longDate(b.startDate)}.
        </p>
        <Link to={`/owner/bookings/${id}`} className="btn btn-primary">
          Back to the booking
        </Link>
      </div>
    )
  }

  if (result === 'FAILED') {
    const failed = [...b.transactions].reverse().find((t) => t.kind === 'BOOKING_CHARGE' && t.status === 'FAILED')
    return (
      <div className="centered-state pay-column">
        <StatusChip tone="stop">Payment failed</StatusChip>
        <h1 className="t-h1">The payment didn’t go through</h1>
        <p className="t-body">
          {failed?.failureReason ? failureReasonLabel[failed.failureReason] : 'The payment provider turned it down.'} Nothing was charged.
        </p>
        {b.paymentDeadline && (
          <p className="t-small text-stone">
            You can try again until {moment(b.paymentDeadline)}, {relative(b.paymentDeadline, clock.now())}.
          </p>
        )}
        <div className="row-actions">
          <Button onClick={() => setResult(null)}>Try again</Button>
          {back}
        </div>
      </div>
    )
  }

  if (!b.allowedActions.includes('PAY')) {
    return (
      <div className="centered-state pay-column">
        <h1 className="t-h2">This booking doesn’t need paying right now.</h1>
        <p className="t-body text-stone">
          {b.paymentSummary === 'PAID' ? 'It’s already paid.' : 'Payment opens once the sitter accepts, and closes at the payment deadline.'}
        </p>
        {back}
      </div>
    )
  }

  const pay = async () => {
    setPaying(true)
    setPayError(null)
    try {
      demo.setPaymentOutcome(outcome)
      const next = await api.bookingAction(actor, id, 'PAY', { method })
      setResult(next.paymentSummary === 'PAID' ? 'PAID' : 'FAILED')
    } catch (err) {
      setPayError((err as Error).message)
    } finally {
      setPaying(false)
    }
  }

  return (
    <div className="pay-column stack">
      <div className="page-head" style={{ marginBottom: 0 }}>
        {back}
        <h1 className="t-h1">Pay for booking</h1>
        {b.paymentDeadline && (
          <p className="t-body text-stone">
            Pay by {moment(b.paymentDeadline)} ({relative(b.paymentDeadline, clock.now())}), or the booking is cancelled and {sitter}’s dates are released.
          </p>
        )}
      </div>

      <section className="panel panel-pad stack" style={{ gap: 'var(--s-4)' }} aria-label="What you’re paying for">
        <p className="t-body">
          <strong>{b.pets}</strong> with {people.full(b.sitterId)}, {stayDates(b.startDate, b.endDate)}
        </p>
        <dl className="price-lines t-body-app">
          <div>
            <dt>
              {money(b.nightlyRate)} × {nightsLabel(b.nights)}
            </dt>
            <dd>{money(b.subtotal)}</dd>
          </div>
          <div>
            <dt>Service fee</dt>
            <dd>{money(b.serviceFee)}</dd>
          </div>
          <div className="price-total">
            <dt>Total</dt>
            <dd>{money(b.total)}</dd>
          </div>
        </dl>
      </section>

      <fieldset className="stack" style={{ gap: 'var(--s-3)' }}>
        <legend className="section-title" style={{ marginBottom: 'var(--s-3)' }}>
          How would you like to pay?
        </legend>
        <div className="choice-list">
          {METHODS.map((m) => (
            <label key={m.id} className="choice">
              <input type="radio" name="method" value={m.id} checked={method === m.id} onChange={() => setMethod(m.id)} />
              <span>
                <span className="block font-semibold">{m.label}</span>
                <span className="block t-small text-stone">{m.detail}</span>
              </span>
            </label>
          ))}
        </div>
        <p className="t-small text-stone">
          {method === 'CARD'
            ? 'Card details go into our payment provider’s secure form, which appears here in the live app. This demo doesn’t collect them.'
            : 'In the live app, WeChat asks you to confirm the payment. This demo doesn’t contact WeChat.'}
        </p>
      </fieldset>

      <fieldset className="demo-panel">
        <legend className="t-small">
          <span className="demo-tag">Demo</span> What should happen when you pay?
        </legend>
        <label className="choice-inline t-small">
          <input type="radio" name="outcome" checked={outcome === 'SUCCEED'} onChange={() => setOutcome('SUCCEED')} /> The payment goes through
        </label>
        <label className="choice-inline t-small">
          <input type="radio" name="outcome" checked={outcome === 'INSUFFICIENT_FUNDS'} onChange={() => setOutcome('INSUFFICIENT_FUNDS')} /> Insufficient funds
        </label>
      </fieldset>

      {payError && <p className="error-text">{payError}</p>}
      <div>
        <Button onClick={pay} disabled={paying}>
          {paying ? 'Paying…' : `Pay ${money(b.total)}`}
        </Button>
      </div>
    </div>
  )
}
