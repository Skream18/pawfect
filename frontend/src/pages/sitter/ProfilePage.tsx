import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api/client'
import { petTypeLabel } from '../../api/labels'
import { DISTRICTS, type PetType, type SitterProfileDraft } from '../../api/provisional'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { Button } from '../../components/Button'
import { Field } from '../../components/Field'
import { Loader } from '../../components/Loader'
import { wholeMoney } from '../../lib/format'

interface Form {
  districtId: string
  bio: string
  skills: string
  petTypes: PetType[]
  rate: string
  radius: string
}

const toForm = (p: SitterProfileDraft | null): Form => ({
  districtId: p?.districtId ?? '',
  bio: p?.bio ?? '',
  skills: p?.skills.join('\n') ?? '',
  petTypes: p?.petTypes ?? [],
  rate: p ? String(p.nightlyRate.amountMinor / 100) : '',
  radius: p ? String(p.radiusKm) : '5',
})

function problems(f: Form) {
  const rate = Number(f.rate)
  const radius = Number(f.radius)
  return {
    districtId: f.districtId ? undefined : 'Choose the district you live in.',
    bio: f.bio.trim().length >= 40 ? undefined : 'Write a few sentences about yourself, at least 40 characters.',
    petTypes: f.petTypes.length ? undefined : 'Choose at least one kind of pet.',
    skills: f.skills.split('\n').some((skill) => skill.trim()) ? undefined : 'Add at least one skill.',
    rate: rate >= 50 && rate <= 2000 ? undefined : 'Set a nightly rate between HK$ 50 and HK$ 2,000.',
    radius: radius >= 1 && radius <= 20 ? undefined : 'Set a distance between 1 and 20 km.',
  }
}

const toDraft = (f: Form): SitterProfileDraft => ({
  districtId: f.districtId,
  bio: f.bio,
  skills: f.skills.split('\n').map((skill) => skill.trim()).filter(Boolean),
  petTypes: f.petTypes,
  nightlyRate: { amountMinor: Math.round(Number(f.rate) * 100), currency: 'HKD' },
  radiusKm: Number(f.radius),
})

function ProfileForm({ initial, hasApplication }: { initial: SitterProfileDraft | null; hasApplication: boolean }) {
  const actor = useActor()
  const [form, setForm] = useState<Form>(() => toForm(initial))
  const [mode, setMode] = useState<'edit' | 'review' | 'saved'>('edit')
  const [touched, setTouched] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const errors = problems(form)
  const shown: Partial<typeof errors> = touched ? errors : {}
  const set = <K extends keyof Form>(key: K, value: Form[K]) => setForm((f) => ({ ...f, [key]: value }))

  const review = (e: FormEvent) => {
    e.preventDefault()
    setTouched(true)
    if (Object.values(errors).some(Boolean)) return
    setMode('review')
  }

  const save = async () => {
    setSaving(true)
    setError(null)
    try {
      await api.saveSitterProfile(actor, toDraft(form))
      setMode('saved')
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSaving(false)
    }
  }

  if (mode === 'saved') {
    return (
      <div className="note stack" style={{ gap: 'var(--s-3)' }}>
        <p className="t-body">Profile saved.</p>
        {hasApplication ? (
          <p className="t-small text-stone">Owners see the changes the next time they open your profile.</p>
        ) : (
          <>
            <p className="t-small text-stone">Next, upload your documents so a Pawfect admin can verify you.</p>
            <div>
              <Link to="/sitter/application" className="btn btn-primary">
                Upload documents
              </Link>
            </div>
          </>
        )}
      </div>
    )
  }

  if (mode === 'review') {
    const district = DISTRICTS.find((d) => d.id === form.districtId)?.name
    const draft = toDraft(form)
    return (
      <div className="stack">
        <p className="t-body text-stone">Check your profile. This is what owners will read.</p>
        <dl className="panel panel-pad summary-list">
          <div>
            <dt>Area</dt>
            <dd>
              {district}, up to {draft.radiusKm} km away
            </dd>
          </div>
          <div>
            <dt>Nightly rate</dt>
            <dd>{wholeMoney(draft.nightlyRate)}</dd>
          </div>
          <div>
            <dt>Looks after</dt>
            <dd>{draft.petTypes.map((p) => petTypeLabel[p]).join(', ')}</dd>
          </div>
          <div>
            <dt>About you</dt>
            <dd>{form.bio}</dd>
          </div>
          {draft.skills.filter((s) => s.trim()).length > 0 && (
            <div>
              <dt>Skills</dt>
              <dd>{draft.skills.filter((s) => s.trim()).join(', ')}</dd>
            </div>
          )}
        </dl>
        {error && <p className="error-text">{error}</p>}
        <div className="row-actions">
          <Button onClick={save} disabled={saving}>
            {saving ? 'Saving…' : 'Save profile'}
          </Button>
          <button type="button" className="text-button link t-small" onClick={() => setMode('edit')}>
            Edit
          </button>
        </div>
      </div>
    )
  }

  return (
    <form className="stack" onSubmit={review} noValidate>
      <div className="field">
        <label className="field-label" htmlFor="p-district">
          Where you live
        </label>
        <select id="p-district" className="select" value={form.districtId} onChange={(e) => set('districtId', e.target.value)} aria-invalid={!!shown.districtId || undefined}>
          <option value="">Choose a district</option>
          {DISTRICTS.map((d) => (
            <option key={d.id} value={d.id}>
              {d.name}
            </option>
          ))}
        </select>
        {shown.districtId && <p className="field-error">{shown.districtId}</p>}
      </div>

      <div className="field" style={{ maxWidth: 560 }}>
        <label className="field-label" htmlFor="p-bio">
          About you
        </label>
        <p className="field-hint">Your home, your experience with pets and how you’d spend the day with theirs.</p>
        <textarea id="p-bio" className="textarea" value={form.bio} onChange={(e) => set('bio', e.target.value)} aria-invalid={!!shown.bio || undefined} />
        {shown.bio && <p className="field-error">{shown.bio}</p>}
      </div>

      <fieldset className="field">
        <legend className="field-label">Pets you look after</legend>
        <div className="checkbox-row">
          {(Object.keys(petTypeLabel) as PetType[]).map((p) => (
            <label key={p} className="choice-inline t-body-app">
              <input
                type="checkbox"
                checked={form.petTypes.includes(p)}
                onChange={(e) => set('petTypes', e.target.checked ? [...form.petTypes, p] : form.petTypes.filter((x) => x !== p))}
              />
              {petTypeLabel[p]}
            </label>
          ))}
        </div>
        {shown.petTypes && <p className="field-error">{shown.petTypes}</p>}
      </fieldset>

      <div className="field" style={{ maxWidth: 560 }}>
        <label className="field-label" htmlFor="p-skills">
          Skills
        </label>
        <p className="field-hint">One per line, e.g. Gives injections, or Handles anxious dogs.</p>
        <textarea id="p-skills" className="textarea" value={form.skills} onChange={(e) => set('skills', e.target.value)} aria-invalid={!!shown.skills || undefined} />
        {shown.skills && <p className="field-error">{shown.skills}</p>}
      </div>

      <div className="date-pair" style={{ maxWidth: 420 }}>
        <Field label="Nightly rate (HK$)" type="number" inputMode="numeric" min={50} max={2000} value={form.rate} onChange={(e) => set('rate', e.target.value)} error={shown.rate} />
        <Field label="Travel distance (km)" type="number" inputMode="numeric" min={1} max={20} value={form.radius} onChange={(e) => set('radius', e.target.value)} error={shown.radius} />
      </div>

      <div>
        <Button type="submit">Review profile</Button>
      </div>
    </form>
  )
}

/** Create/Update Sitter Profile (§3.2.1). */
export default function ProfilePage() {
  const actor = useActor()
  const { data, error } = useApi(async () => {
    const [profile, application] = await Promise.all([api.getMySitterProfile(actor), api.getMyApplication(actor)])
    return { profile, application }
  }, [actor.userId])

  if (error) return <p className="error-text">Your profile didn’t load. {error.message}</p>
  if (!data) return <Loader label="Loading your profile" />

  return (
    <div className="form-column">
      <div className="page-head">
        <h1 className="t-h1">{data.profile ? 'Your sitter profile' : 'Write your sitter profile'}</h1>
        <p className="t-body text-stone">Owners read this before they send you a request. Be specific about what you’re good at.</p>
      </div>
      <ProfileForm key={actor.userId} initial={data.profile} hasApplication={!!data.application} />
    </div>
  )
}
