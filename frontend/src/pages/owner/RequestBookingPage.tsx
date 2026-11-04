import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { api } from '../../api/client'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { Button } from '../../components/Button'
import { Field } from '../../components/Field'
import { Loader } from '../../components/Loader'
import { money, nightsLabel } from '../../lib/format'

/** Send Booking Request (§3.3.2). */
export default function RequestBookingPage() {
  const { id = '' } = useParams()
  const [params] = useSearchParams()
  const actor = useActor()
  const navigate = useNavigate()
  const { data: sitter, error: sitterError } = useApi(() => api.getSitter(actor, id), [id])

  const [startDate, setStart] = useState(params.get('start') ?? '')
  const [endDate, setEnd] = useState(params.get('end') ?? '')
  const [pets, setPets] = useState('')
  const [instructions, setInstructions] = useState('')
  const [touched, setTouched] = useState(false)
  const [sending, setSending] = useState(false)
  const [sendError, setSendError] = useState<string | null>(null)

  const datesChosen = !!(startDate && endDate)
  const datesError = datesChosen && endDate <= startDate ? 'The end date must be after the start date.' : null
  const { data: quote, error: quoteError } = useApi(
    () => (datesChosen && !datesError ? api.quoteBooking(actor, id, startDate, endDate) : Promise.resolve(null)),
    [id, startDate, endDate],
  )

  if (sitterError) {
    return (
      <div className="centered-state">
        <h1 className="t-h2">This sitter isn’t available.</h1>
        <Link to="/owner/search" className="link">
          Back to search
        </Link>
      </div>
    )
  }
  if (!sitter) return <Loader label="Loading the request form" />
  const first = sitter.name.split(' ')[0]

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setTouched(true)
    if (!datesChosen || datesError || quoteError || !pets.trim()) return
    setSending(true)
    setSendError(null)
    try {
      const booking = await api.requestBooking(actor, { sitterId: id, pets, startDate, endDate, instructions })
      navigate(`/owner/bookings/${booking.id}`)
    } catch (err) {
      setSendError((err as Error).message)
      setSending(false)
    }
  }

  return (
    <>
      <div className="page-head">
        <Link to={`/owner/sitters/${id}?${params}`} className="link back-link">
          Back to {first}’s profile
        </Link>
        <h1 className="t-h1">Ask {first} to look after your pets</h1>
        <p className="t-body text-stone">{first} has 24 hours to accept. You can chat once they accept and you pay.</p>
      </div>

      <form className="split" onSubmit={submit} noValidate>
        <div className="stack">
          <fieldset className="field" style={{ maxWidth: 'none' }}>
            <legend className="field-label">Dates</legend>
            <div className="date-pair" style={{ maxWidth: 420 }}>
              <input
                className="field-input"
                type="date"
                aria-label="Start date"
                value={startDate}
                onChange={(e) => setStart(e.target.value)}
                aria-invalid={(touched && !startDate) || !!datesError || undefined}
              />
              <input
                className="field-input"
                type="date"
                aria-label="End date"
                value={endDate}
                onChange={(e) => setEnd(e.target.value)}
                aria-invalid={(touched && !endDate) || !!datesError || undefined}
              />
            </div>
            {(datesError || quoteError) && <p className="field-error">{datesError ?? quoteError?.message}</p>}
            {touched && !datesChosen && <p className="field-error">Choose the first and last day of the stay.</p>}
          </fieldset>

          <Field
            label="Which pets?"
            hint="Names and what they are, e.g. Bao (dog) and Mochi (cat)."
            value={pets}
            onChange={(e) => setPets(e.target.value)}
            error={touched && !pets.trim() ? `Tell ${first} which pets they’ll look after.` : undefined}
          />

          <div className="field" style={{ maxWidth: 560 }}>
            <label className="field-label" htmlFor="instructions">
              Anything {first} should know (optional)
            </label>
            <p className="field-hint">Feeding, medication, habits. This is sent as your first message.</p>
            <textarea id="instructions" className="textarea" value={instructions} onChange={(e) => setInstructions(e.target.value)} />
          </div>
        </div>

        <aside className="split-aside panel panel-pad stack" aria-label="Price">
          <h2 className="section-title">Price</h2>
          {quote ? (
            <dl className="price-lines t-body-app">
              <div>
                <dt>
                  {money(sitter.nightlyRate)} × {nightsLabel(quote.nights)}
                </dt>
                <dd>{money(quote.subtotal)}</dd>
              </div>
              <div>
                <dt>Service fee</dt>
                <dd>{money(quote.serviceFee)}</dd>
              </div>
              <div className="price-total">
                <dt>Total</dt>
                <dd>{money(quote.total)}</dd>
              </div>
            </dl>
          ) : (
            <p className="t-small text-stone">Choose dates to see the price.</p>
          )}
          <p className="t-small text-stone">You won’t be charged now. You pay once {first} accepts.</p>
          {sendError && <p className="error-text">{sendError}</p>}
          <Button type="submit" disabled={sending}>
            {sending ? 'Sending…' : 'Send request'}
          </Button>
        </aside>
      </form>
    </>
  )
}
