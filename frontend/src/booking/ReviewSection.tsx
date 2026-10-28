import { useState, type FormEvent } from 'react'
import { ReportButton } from '../moderation/ReportButton'
import { api, type Actor } from '../api/client'
import type { BookingView } from '../api/types'
import { useApi } from '../api/useApi'
import { Button } from '../components/Button'

export function Stars({ rating }: { rating: number }) {
  const value = Number.isFinite(rating) ? Math.min(5, Math.max(0, rating)) : 0
  return <span className="stars-static" role="img" aria-label={`${value} out of 5 stars`} style={{display: 'inline-flex', gap: '2px', letterSpacing: 0, verticalAlign: 'middle'}}>
    {[0,1,2,3,4].map(index => <span key={index} aria-hidden="true" style={{position: 'relative', display: 'inline-block', lineHeight: 1}}>
      <span className="text-field">{'\u2605'}</span>
      <span style={{position: 'absolute', inset: '0 auto 0 0', width: `${Math.min(1, Math.max(0, value-index))*100}%`, overflow: 'hidden', whiteSpace: 'nowrap'}}>{'\u2605'}</span>
    </span>)}
  </span>
}

/** Submit Review (§3.5.1): only after a completed stay, once, and locked after sending. */
export function ReviewSection({ booking, actor, sitterName }: { booking: BookingView; actor: Actor; sitterName: string }) {
  const canReview = booking.allowedActions.includes('LEAVE_REVIEW')
  const { data: review, error: reviewError, loading: reviewLoading, reload } = useApi(
    () => (booking.status === 'COMPLETED' ? api.getBookingReview(actor, booking.id) : Promise.resolve(null)),
    [booking.id, booking.status, canReview],
  )
  const [rating, setRating] = useState(0)
  const [comment, setComment] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [sending, setSending] = useState(false)

  if (booking.status === 'COMPLETED' && reviewError) return <section className="panel panel-pad stack"><p className="error-text" role="alert">Could not load the review. {reviewError.message}</p><Button variant="quiet" type="button" onClick={reload}>Try again</Button></section>
  if (booking.status === 'COMPLETED' && reviewLoading && review === undefined) return <p className="panel panel-pad" role="status">Loading review...</p>
  if (!canReview && !review && booking.status === 'COMPLETED' && actor.role === 'OWNER') return <section className="panel panel-pad"><h2 className="section-title">Previously reviewed</h2><p>This booking was marked reviewed before feedback storage was added. The original rating and comment are unavailable; another review cannot be submitted.</p></section>
  if (!canReview && !review) return null

  if (!canReview && review?.removedAt) return <section className="panel panel-pad"><h2 className="section-title">Review removed</h2><p>This review was removed after an admin investigation. A second review cannot be submitted for this booking.</p></section>

  if (!canReview && review) {
    return (
      <section className="panel panel-pad stack" aria-labelledby="review-title">
        <h2 id="review-title" className="section-title">
          {actor.role === 'OWNER' ? 'Your review' : `${review.ownerName}’s review`}
        </h2>
        <Stars rating={review.rating} />
        {actor.role === 'SITTER' && <ReportButton actor={actor} reviewId={review.id} />}
        {review.comment && <p className="t-body">{review.comment}</p>}
        {actor.role === 'OWNER' && <p className="t-small text-stone">Reviews can’t be edited once they’re sent.</p>}
      </section>
    )
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (sending) return
    if (!rating) {
      setError('Choose a rating from 1 to 5 stars.')
      return
    }
    setSending(true)
    setError(null)
    try {
      await api.bookingAction(actor, booking.id, 'LEAVE_REVIEW', { rating, comment })
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSending(false)
    }
  }

  return (
    <form className="panel panel-pad stack" onSubmit={submit} aria-labelledby="review-title">
      <h2 id="review-title" className="section-title">
        How was the stay with {sitterName}?
      </h2>
      <fieldset className="field">
        <legend className="field-label">Rating</legend>
        <div className="star-input" role="radiogroup">
          {[1, 2, 3, 4, 5].map((n) => (
            <span key={n}>
              <input
                type="radio"
                name="rating"
                id={`rating-${n}`}
                value={n}
                className="sr-only-input"
                checked={rating === n}
                onChange={() => setRating(n)}
              />
              <label htmlFor={`rating-${n}`} data-on={n <= rating} aria-label={`${n} star${n === 1 ? '' : 's'}`}>
                ★
              </label>
            </span>
          ))}
        </div>
      </fieldset>
      <div className="field">
        <label className="field-label" htmlFor="review-comment">
          Comment (optional)
        </label>
        <textarea id="review-comment" className="textarea" value={comment} onChange={(e) => setComment(e.target.value)} />
      </div>
      {error && <p className="error-text" role="alert">{error}</p>}
      <p className="t-small text-stone">You can’t edit a review after you send it. Ratings appear on {sitterName}’s profile once they have three.</p>
      <div>
        <Button type="submit" disabled={sending}>
          {sending ? 'Sending…' : 'Send review'}
        </Button>
      </div>
    </form>
  )
}
