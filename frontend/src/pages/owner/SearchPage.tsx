import { Stars } from '../../booking/ReviewSection'
import { Link, useSearchParams } from 'react-router-dom'
import { api } from '../../api/client'
import { petTypeLabel } from '../../api/labels'
import { DISTRICTS, type PetType, type SitterProfileView, type SitterSearch } from '../../api/provisional'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { Loader } from '../../components/Loader'
import { Photo } from '../../components/Photo'
import { VerifiedMark } from '../../components/VerifiedMark'
import { stayDates, wholeMoney } from '../../lib/format'

const districtName = (id: string) => DISTRICTS.find((d) => d.id === id)?.name ?? id

function ratingLine(s: SitterProfileView) {
  if (s.averageRating !== undefined) return <span style={{display: 'inline-flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap'}}><Stars rating={s.averageRating} /><span>{s.averageRating.toFixed(1)} rating from {s.reviewCount} reviews</span></span>
  return 'New on Pawfect. Ratings show after 3 stays.'
}

function SitterRow({ sitter, query }: { sitter: SitterProfileView; query: string }) {
  return (
    <Link to={`/owner/sitters/${sitter.id}${query}`} className="list-row" style={{ gridTemplateColumns: '72px minmax(0, 1fr)' }}>
      <Photo ratio="4/5" alt="" initial={sitter.name.charAt(0)} className="avatar" />
      <span className="list-row-body">
        <span className="list-row-top">
          <span className="list-row-title">{sitter.name}</span>
          <span className="num t-body-app font-semibold">{wholeMoney(sitter.nightlyRate)} a night</span>
        </span>
        <VerifiedMark />
        <span className="t-small text-stone">
          {districtName(sitter.districtId)}
          {sitter.distanceKm !== undefined && `, ${sitter.distanceKm.toFixed(1)} km away`}. Covers {sitter.radiusKm} km.
        </span>
        <span className="t-small text-stone">
          {sitter.petTypes.map((p) => petTypeLabel[p]).join(', ')}. {sitter.skills.slice(0, 2).join('. ')}.
        </span>
        <span className="t-small">{ratingLine(sitter)}</span>
      </span>
    </Link>
  )
}

/** Search for Sitter (§3.3.1). */
export default function SearchPage() {
  const actor = useActor()
  const [params, setParams] = useSearchParams()
  const search: SitterSearch = {
    petType: (params.get('pet') as PetType) || undefined,
    startDate: params.get('start') || undefined,
    endDate: params.get('end') || undefined,
    districtId: params.get('district') ?? 'tai-hang',
  }
  const datesInvalid = !!(search.startDate && search.endDate && search.endDate <= search.startDate)
  const { data, error } = useApi(
    () => (datesInvalid ? Promise.resolve([]) : api.listSitters(actor, search)),
    [params.toString(), actor.userId],
  )

  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    setParams(next, { replace: true })
  }

  const query = search.startDate && search.endDate && !datesInvalid ? `?start=${search.startDate}&end=${search.endDate}` : ''
  const where = search.districtId ? ` near ${districtName(search.districtId)}` : ''
  const when = query ? ` for ${stayDates(search.startDate!, search.endDate!)}` : ''

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Find a sitter</h1>
        <p className="t-body text-stone">Every sitter here has passed an ID and background check.</p>
      </div>

      <div className="search-layout">
        <form className="search-filters panel panel-pad" role="search" onSubmit={(e) => e.preventDefault()}>
          <div className="field">
            <label className="field-label" htmlFor="f-district">
              Where
            </label>
            <select id="f-district" className="select" value={search.districtId ?? ''} onChange={(e) => set('district', e.target.value)}>
              <option value="">Anywhere in Hong Kong</option>
              {DISTRICTS.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.name}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label className="field-label" htmlFor="f-pet">
              Pets
            </label>
            <select id="f-pet" className="select" value={search.petType ?? ''} onChange={(e) => set('pet', e.target.value)}>
              <option value="">Any pets</option>
              {(Object.keys(petTypeLabel) as PetType[]).map((p) => (
                <option key={p} value={p}>
                  {petTypeLabel[p]}
                </option>
              ))}
            </select>
          </div>
          <fieldset className="field">
            <legend className="field-label">Dates</legend>
            <div className="date-pair">
              <input
                className="field-input"
                type="date"
                aria-label="Start date"
                value={search.startDate ?? ''}
                onChange={(e) => set('start', e.target.value)}
                aria-invalid={datesInvalid || undefined}
              />
              <input
                className="field-input"
                type="date"
                aria-label="End date"
                value={search.endDate ?? ''}
                onChange={(e) => set('end', e.target.value)}
                aria-invalid={datesInvalid || undefined}
              />
            </div>
            {datesInvalid && <p className="field-error">The end date must be after the start date.</p>}
          </fieldset>
          {params.toString() && (
            <button type="button" className="text-button link t-small" style={{ justifySelf: 'start' }} onClick={() => setParams({}, { replace: true })}>
              Clear filters
            </button>
          )}
        </form>

        <section aria-live="polite" aria-busy={!data && !error}>
          {error && <p className="error-text">{error.message}</p>}
          {!data && !error && <Loader variant="inline" label="Finding sitters near you" />}
          {data && data.length === 0 && !error && (
            <div className="centered-state">
              <h2 className="t-h2">No sitters are free{where}{when}.</h2>
              <p className="t-body text-stone">Try a nearby district, different dates or any pets.</p>
              <button type="button" className="text-button link" onClick={() => setParams({}, { replace: true })}>
                Clear filters
              </button>
            </div>
          )}
          {data && data.length > 0 && (
            <>
              <p className="t-small text-stone" style={{ marginBottom: 'var(--s-3)' }}>
                {data.length} sitter{data.length === 1 ? '' : 's'} free{where}
                {when}, closest first.
              </p>
              <ul className="list panel">
                {data.map((s) => (
                  <li key={s.id}>
                    <SitterRow sitter={s} query={query} />
                  </li>
                ))}
              </ul>
            </>
          )}
        </section>
      </div>
    </>
  )
}
