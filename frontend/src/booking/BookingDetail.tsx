import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiError, api, clock, type Actor } from '../api/client'
import {
  bookingActionLabel,
  bookingStatusLabel,
  cancellationReasonLabel,
  declineReasonLabel,
  failureReasonLabel,
  paymentMethodLabel,
  paymentSummaryLabel,
} from '../api/labels'
import type { BookingAction, BookingView, TransactionView } from '../api/types'
import { useApi } from '../api/useApi'
import { usePeople } from '../app/usePeople'
import { Button } from '../components/Button'
import { Loader } from '../components/Loader'
import { StatusChip, type StatusTone } from '../components/StatusChip'
import { longDate, money, moment, nightsLabel, relative } from '../lib/format'
import { BookingTimeline } from './BookingTimeline'
import { DemoPanel } from './DemoPanel'
import { ReviewSection } from './ReviewSection'
import { ReportButton } from '../moderation/ReportButton'

const PRIMARY: BookingAction[] = ['ACCEPT', 'PAY', 'CHECK_IN', 'CHECK_OUT']

const transactionTone: Record<TransactionView['status'], StatusTone> = {
  PENDING: 'pending',
  PROCESSING: 'pending',
  SUCCEEDED: 'ok',
  FAILED: 'stop',
}
const transactionKindLabel: Record<TransactionView['kind'], string> = {
  BOOKING_CHARGE: 'Payment',
  REFUND: 'Refund',
  SITTER_PAYOUT: 'Payout to sitter',
}
const transactionStatusLabel: Record<TransactionView['status'], string> = {
  PENDING: 'Pending',
  PROCESSING: 'Processing',
  SUCCEEDED: 'Done',
  FAILED: 'Failed',
}

const refundDestination = (method?: TransactionView['method']) => (method === 'WECHAT_PAY' ? 'WeChat Pay account' : 'card')

/** The sentence that explains where this booking stands and what happens next. */
function StatusNote({ b, isOwner, owner, sitter }: { b: BookingView; isOwner: boolean; owner: string; sitter: string }) {
  const now = clock.now()
  const lastCharge = [...b.transactions].reverse().find((t) => t.kind === 'BOOKING_CHARGE')
  const refund = b.transactions.find((t) => t.kind === 'REFUND')

  switch (b.status) {
    case 'PENDING':
      if (isOwner) {
        return (
          <div className="note note-pending">
            <p className="t-body">Waiting for {sitter} to reply. You can chat once they accept and you pay.</p>
          </div>
        )
      }
      return (
        <div className="note note-pending">
          <p className="t-body">Reply by {moment(b.replyDeadline)} ({relative(b.replyDeadline, now)}).</p>
          <p className="t-small text-stone">If you don’t reply, the request expires and the dates stay free.</p>
        </div>
      )
    case 'CONFIRMED':
      if (b.paymentSummary === 'PAID') {
        return (
          <div className="note">
            <p className="t-body">Paid. {isOwner ? `${sitter} checks in` : 'You can check in'} from {longDate(b.startDate)}.</p>
          </div>
        )
      }
      return (
        <div className="note note-pending">
          {b.paymentSummary === 'PAYMENT_FAILED' && lastCharge?.failureReason && (
            <p className="t-body">The last payment failed. {failureReasonLabel[lastCharge.failureReason]} Nothing was charged.</p>
          )}
          <p className="t-body">
            {isOwner ? 'Pay' : `${owner} needs to pay`} by {moment(b.paymentDeadline!)} ({relative(b.paymentDeadline!, now)}).
          </p>
          <p className="t-small text-stone">
            {isOwner ? `Otherwise the booking is cancelled and ${sitter}’s dates are released.` : 'Otherwise the booking is cancelled and your dates are released.'}
          </p>
        </div>
      )
    case 'IN_PROGRESS':
      return (
        <div className="note">
          <p className="t-body">
            {isOwner ? `${sitter} has checked in. Photo and video updates arrive in the messages.` : 'The stay is under way. Send photo and video updates in the messages.'}
          </p>
          <p className="t-small text-stone">The stay ends on {longDate(b.endDate)}.</p>
        </div>
      )
    case 'COMPLETED':
      return (
        <div className="note">
          <p className="t-body">The stay ended on {longDate(b.endDate)}.</p>
        </div>
      )
    case 'DECLINED':
      return (
        <div className="note note-stop">
          <p className="t-body">{declineReasonLabel[b.declineReason ?? 'SITTER_DECLINED'](sitter)}</p>
          {isOwner && <p className="t-small text-stone">You weren’t charged. Your dates are free to book with someone else.</p>}
        </div>
      )
    case 'EXPIRED':
      return (
        <div className="note note-stop">
          <p className="t-body">{sitter} didn’t reply within 24 hours, so this request expired.</p>
          {isOwner && <p className="t-small text-stone">You weren’t charged. Your dates are free to book with someone else.</p>}
        </div>
      )
    case 'CANCELLED':
      return (
        <div className="note note-stop">
          <p className="t-body">{cancellationReasonLabel[b.cancellationReason ?? 'OWNER_CANCELLED'](owner, sitter)}</p>
          {refund && isOwner && (
            <p className="t-small text-stone">
              {refund.status === 'SUCCEEDED'
                ? `A full refund of ${money(refund.amount)} went back to your ${refundDestination(refund.method)}.`
                : refund.status === 'FAILED'
                  ? `The refund of ${money(refund.amount)} couldn’t reach your ${refundDestination(refund.method)}. Pawfect support will retry it; you don’t need to do anything.`
                  : `A full refund of ${money(refund.amount)} is on its way to your ${refundDestination(refund.method)}.`}
            </p>
          )}
        </div>
      )
  }
}

function Actions({ b, actor, owner, sitter, payTo }: { b: BookingView; actor: Actor; owner: string; sitter: string; payTo: string }) {
  const [pending, setPending] = useState<BookingAction | null>(null)
  const [confirmingCancel, setConfirmingCancel] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const actions = b.allowedActions.filter((a) => !['SEND_MESSAGE', 'SEND_PHOTO_UPDATE', 'LEAVE_REVIEW'].includes(a))
  if (actions.length === 0) return null

  const run = async (action: BookingAction) => {
    setPending(action)
    setError(null)
    try {
      await api.bookingAction(actor, b.id, action)
      setConfirmingCancel(false)
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setPending(null)
    }
  }

  const withdraw = b.status === 'PENDING'
  const cancelLabel = withdraw ? 'Withdraw request' : bookingActionLabel.CANCEL
  const refundLine =
    b.paymentSummary === 'PAID' && actor.role === 'OWNER'
      ? ` You’ll get a full refund of ${money(b.total)} to the way you paid.`
      : b.paymentSummary === 'PAID'
        ? ` ${owner} gets a full refund.`
        : ''

  return (
    <div className="stack" style={{ gap: 'var(--s-3)' }}>
      {confirmingCancel ? (
        <div className="note note-stop">
          <p className="t-body">
            {withdraw ? `Withdraw this request? ${sitter} won’t be able to accept it.` : `Cancel this booking?${refundLine}`}
          </p>
          <div className="row-actions">
            <Button variant="quiet" onClick={() => run('CANCEL')} disabled={pending !== null}>
              {pending === 'CANCEL' ? 'Cancelling…' : cancelLabel}
            </Button>
            <button type="button" className="text-button link t-small" onClick={() => setConfirmingCancel(false)}>
              {withdraw ? 'Keep request' : 'Keep booking'}
            </button>
          </div>
        </div>
      ) : (
        <div className="row-actions">
          {actions.map((action) => {
            if (action === 'PAY') {
              return (
                <Link key={action} to={payTo} className="btn btn-primary">
                  {bookingActionLabel.PAY}
                </Link>
              )
            }
            if (action === 'CANCEL') {
              return (
                <button key={action} type="button" className="text-button link t-small" onClick={() => setConfirmingCancel(true)}>
                  {cancelLabel}
                </button>
              )
            }
            return (
              <Button key={action} variant={PRIMARY.includes(action) ? 'primary' : 'quiet'} onClick={() => run(action)} disabled={pending !== null}>
                {pending === action ? 'Working…' : bookingActionLabel[action]}
              </Button>
            )
          })}
        </div>
      )}
      {error && <p className="error-text">{error}</p>}
    </div>
  )
}

function Payments({ b, actor }: { b: BookingView; actor: Actor }) {
  const isOwner = actor.role === 'OWNER'
  const shown = b.transactions.filter((t) => (isOwner ? t.kind !== 'SITTER_PAYOUT' : t.kind === 'SITTER_PAYOUT'))
  return (
    <section className="panel panel-pad stack" aria-labelledby="price-title">
      <h2 id="price-title" className="section-title">
        {isOwner ? 'Price' : 'Earnings'}
      </h2>
      <dl className="price-lines t-body-app">
        <div>
          <dt>
            {money(b.nightlyRate)} × {nightsLabel(b.nights)}
          </dt>
          <dd>{money(b.subtotal)}</dd>
        </div>
        {isOwner ? (
          <>
            <div>
              <dt>Service fee</dt>
              <dd>{money(b.serviceFee)}</dd>
            </div>
            <div className="price-total">
              <dt>Total</dt>
              <dd>{money(b.total)}</dd>
            </div>
          </>
        ) : (
          <div className="price-total">
            <dt>You’re paid</dt>
            <dd>{money(b.subtotal)}</dd>
          </div>
        )}
      </dl>
      {shown.length > 0 && (
        <ul className="list t-small">
          {shown.map((t) => (
            <li key={t.id} className="list-row-top" style={{ paddingBlock: 'var(--s-3)' }}>
              <span>
                {transactionKindLabel[t.kind]}
                {t.method && `, ${paymentMethodLabel[t.method]}`}
                <span className="text-stone"> {moment(t.createdAt)}</span>
              </span>
              <span className="chips">
                <span className="num">{money(t.amount)}</span>
                <StatusChip tone={transactionTone[t.status]}>{transactionStatusLabel[t.status]}</StatusChip>
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

interface Props {
  id: string
  actor: Actor
  backTo: string
  payTo: string
}

export function BookingDetail({ id, actor, backTo, payTo }: Props) {
  const people = usePeople()
  const { data: b, error } = useApi(() => api.getBooking(actor, id), [id, actor.userId])

  if (error) {
    return (
      <div className="centered-state">
        <h1 className="t-h2">{error instanceof ApiError && error.status === 404 ? 'This booking isn’t here.' : 'This booking didn’t load.'}</h1>
        <p className="t-body text-stone">
          {error instanceof ApiError && error.status === 404 ? 'It may belong to someone else, or the demo data was reset.' : error.message}
        </p>
        <Link to={backTo} className="link">
          Back to your bookings
        </Link>
      </div>
    )
  }
  if (!b) return <Loader label="Loading the booking" />

  const isOwner = actor.role === 'OWNER'
  const sitter = people.first(b.sitterId)
  const owner = people.first(b.ownerId)
  const otherName = isOwner ? sitter : owner
  const status = bookingStatusLabel[b.status]
  const payment = paymentSummaryLabel[b.paymentSummary]

  return (
    <>
      <div className="page-head">
        <Link to={backTo} className="link back-link">
          {isOwner ? 'All bookings' : 'All requests and stays'}
        </Link>
        <h1 className="t-h1">{isOwner ? `${b.pets} with ${people.full(b.sitterId)}` : `${b.pets} for ${people.full(b.ownerId)}`}</h1>
        <p className="t-lead text-stone num">
          {longDate(b.startDate)} to {longDate(b.endDate)}, {nightsLabel(b.nights)}
        </p>
        <div className="chips">
          <StatusChip tone={status.tone}>{status.label}</StatusChip>
          {payment && <StatusChip tone={payment.tone}>{payment.label}</StatusChip>}
        </div>
      </div>

      <div className="split">
        <div className="stack">
          <BookingTimeline booking={b} />
          <StatusNote b={b} isOwner={isOwner} owner={owner} sitter={sitter} />
          <Actions b={b} actor={actor} owner={owner} sitter={sitter} payTo={payTo} />
          <ReviewSection booking={b} actor={actor} sitterName={sitter} />
          <ReportButton actor={actor} userId={isOwner ? b.sitterId : b.ownerId} />
          <Payments b={b} actor={actor} />
          <DemoPanel booking={b} actor={actor} otherName={otherName} />
        </div>
        <div className="split-aside">
          <section className="panel panel-pad stack" aria-label={`Messages with ${otherName}`}>
            <h2 className="t-small font-semibold">Messages with {otherName}</h2>
            <p className="t-small text-stone">Phone numbers and addresses stay private. Everything stays in Pawfect.</p>
            <Link to={`${isOwner ? '/owner' : '/sitter'}/messages/${b.id}`} className="btn btn-primary">
              View messages
            </Link>
          </section>
        </div>
      </div>
    </>
  )
}
