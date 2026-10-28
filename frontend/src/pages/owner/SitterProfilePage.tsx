import { useState } from 'react'
import { ReportButton } from '../../moderation/ReportButton'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { api } from '../../api/client'
import { petTypeLabel } from '../../api/labels'
import { DISTRICTS } from '../../api/provisional'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { Stars } from '../../booking/ReviewSection'
import { Button } from '../../components/Button'
import { Loader } from '../../components/Loader'
import { Photo } from '../../components/Photo'
import { VerifiedMark } from '../../components/VerifiedMark'
import { shortDate, wholeMoney } from '../../lib/format'

/** A sitter's profile as an owner sees it (§2.4.2, §2.4.5). */
export default function SitterProfilePage() {
  const { id = '' } = useParams()
  const [params] = useSearchParams()
  const actor = useActor()
  const { data: sitter, error } = useApi(() => api.getSitter(actor, id), [id])
  const navigate = useNavigate()
  const [opening, setOpening] = useState(false)
  const [messageError, setMessageError] = useState<string | null>(null)

  const message = async () => {
    setOpening(true)
    setMessageError(null)
    try {
      const conversation = await api.startConversation(actor, id)
      navigate(`/owner/messages/${conversation.id}`)
    } catch (err) {
      setMessageError((err as Error).message)
      setOpening(false)
    }
  }

  if (error) {
    return (
      <div className="centered-state">
        <h1 className="t-h2">This sitter isn’t available.</h1>
        <p className="t-body text-stone">{error.message}</p>
        <Link to="/owner/search" className="link">
          Back to search
        </Link>
      </div>
    )
  }
  if (!sitter) return <Loader label="Loading the profile" />

  const first = sitter.name.split(' ')[0]
  const district = DISTRICTS.find((d) => d.id === sitter.districtId)?.name
  const ratingsShown = sitter.averageRating !== undefined
  const reviews = sitter.reviews

  return (
    <>
      <div className="page-head">
        <Link to={`/owner/search${params.toString() ? `?${params}` : ''}`} className="link back-link">
          Back to search
        </Link>
      </div>

      <div className="split">
        <div className="stack">
          <div className="profile-head">
            <Photo ratio="4/5" alt="" initial={sitter.name.charAt(0)} className="profile-photo" />
            <div className="stack" style={{ gap: 'var(--s-2)' }}>
              <h1 className="t-h1">{sitter.name}</h1>
              <VerifiedMark />
              <p className="t-body text-stone">
                Lives in {district}. Looks after pets within {sitter.radiusKm} km.
              </p>
            </div>
          </div>

          <ReportButton actor={actor} userId={sitter.id} />
          <section className="stack" style={{ gap: 'var(--s-3)' }} aria-labelledby="about">
            <h2 id="about" className="section-title">
              About {first}
            </h2>
            <p className="t-body">{sitter.bio}</p>
          </section>

          <section className="stack" style={{ gap: 'var(--s-3)' }} aria-labelledby="looks-after">
            <h2 id="looks-after" className="section-title">
              Looks after
            </h2>
            <p className="t-body">{sitter.petTypes.map((p) => petTypeLabel[p]).join(', ')}</p>
            <ul className="list t-body" style={{ maxWidth: '40ch' }}>
              {sitter.skills.map((s) => (
                <li key={s} style={{ paddingBlock: 'var(--s-2)' }}>
                  {s}
                </li>
              ))}
            </ul>
          </section>

          <section className="stack" aria-labelledby="reviews">
            <div className="stack" style={{ gap: 'var(--s-2)' }}>
              <h2 id="reviews" className="section-title">
                Reviews
              </h2>
              {ratingsShown ? (
                <p className="t-body" style={{display: 'flex', alignItems: 'center', gap: '0.65rem', flexWrap: 'wrap'}}>
                  <Stars rating={sitter.averageRating!} />
                  <span>{sitter.averageRating!.toFixed(1)} rating from {sitter.reviewCount} reviews</span>
                </p>
              ) : (
                <p className="t-body text-stone">
                  New on Pawfect. {first}’s rating shows after 3 stays
                  {sitter.reviewCount > 0 ? `; they have ${sitter.reviewCount} so far.` : '.'}
                </p>
              )}
            </div>
            {reviews.length > 0 && (
              <ul className="list">
                {reviews.map((r) => (
                  <li key={r.id} className="stack sitter-review-row" style={{ gap: 'var(--s-2)', paddingBlock: 'var(--s-4)' }}>
                    <div className="review-rating-row"><Stars rating={r.rating} /></div>
                    {r.comment && <p className="t-body">{r.comment}</p>}
                    <p className="t-small text-stone">
                      {r.ownerName}, {shortDate(r.createdAt.slice(0, 10))}
                    </p>
                    <ReportButton actor={actor} reviewId={r.id} iconOnly />
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>

        <aside className="split-aside panel panel-pad stack" aria-label="Book this sitter">
          <p>
            <span className="t-h2 num" style={{ fontFamily: 'var(--font-display)' }}>
              {wholeMoney(sitter.nightlyRate)}
            </span>{' '}
            <span className="text-stone">a night</span>
          </p>
          <p className="t-small text-stone">
            {first} has 24 hours to accept your request. You only pay once they do, plus a service fee.
          </p>
          <Link to={`/owner/sitters/${sitter.id}/request${params.toString() ? `?${params}` : ''}`} className="btn btn-primary">
            Request a booking
          </Link>
          <div className="stack" style={{ gap: 'var(--s-2)' }}>
            <Button variant="quiet" onClick={message} disabled={opening}>
              {opening ? 'Opening…' : `Message ${first}`}
            </Button>
            <p className="t-small text-stone">Ask {first} anything before you book.</p>
            {messageError && <p className="error-text">{messageError}</p>}
          </div>
        </aside>
      </div>
    </>
  )
}
