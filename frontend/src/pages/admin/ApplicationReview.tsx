import { useState, type FormEvent, type ReactNode } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, clock } from '../../api/client'
import { backgroundCheckLabel, documentKindLabel, petTypeLabel, verificationStatusLabel } from '../../api/labels'
import { DISTRICTS, type ApplicationActionInput } from '../../api/provisional'
import type { VerificationAction, VerificationApplicationView } from '../../api/types'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { Button } from '../../components/Button'
import { Loader } from '../../components/Loader'
import { StatusChip } from '../../components/StatusChip'
import { hkToday, plusDays } from '../../lib/dates'
import { longDate, moment, wholeMoney } from '../../lib/format'

function Disclosure({ label, children }: { label: string; children: (close: () => void) => ReactNode }) {
  const [open, setOpen] = useState(false)
  if (!open) {
    return (
      <button type="button" className="text-button link t-small" style={{ justifySelf: 'start' }} onClick={() => setOpen(true)}>
        {label}
      </button>
    )
  }
  return <div className="stack" style={{ gap: 'var(--s-3)' }}>{children(() => setOpen(false))}</div>
}

function Decision({ a, first }: { a: VerificationApplicationView; first: string }) {
  const actor = useActor()
  const people = usePeople()
  const [pending, setPending] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [method, setMethod] = useState<'MANUAL' | 'PROVIDER'>('MANUAL')
  const today = hkToday(clock.now())
  const [note, setNote] = useState('')
  const [deadline, setDeadline] = useState(plusDays(today, 7))
  const [reason, setReason] = useState('')
  const [reapplyAfter, setReapplyAfter] = useState(plusDays(today, 90))
  const can = (action: VerificationAction) => a.allowedActions.includes(action)
  const check = a.backgroundChecks[a.backgroundChecks.length - 1]

  const run = async (key: string, action: VerificationAction, input: ApplicationActionInput = {}) => {
    setPending(key)
    setError(null)
    try {
      await api.applicationAction(actor, a.id, action, input)
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setPending(null)
    }
  }

  const submitRevision = (e: FormEvent) => {
    e.preventDefault()
    if (!note.trim()) return setError(`Tell ${first} what to change.`)
    void run('revision', 'REQUEST_REVISION', { note, deadline })
  }
  const submitReject = (e: FormEvent) => {
    e.preventDefault()
    if (!reason.trim()) return setError(`Tell ${first} why the application wasn’t approved.`)
    void run('reject', 'REJECT', { reason, reapplyAfter })
  }

  if (a.status === 'APPROVED') {
    return <p className="t-body">Approved {a.decidedAt && moment(a.decidedAt)}. {first} appears in search with a Verified mark.</p>
  }
  if (a.status === 'REJECTED') {
    return (
      <div className="stack" style={{ gap: 'var(--s-2)' }}>
        <p className="t-body">Not approved {a.decidedAt && moment(a.decidedAt)}.</p>
        <p className="t-small text-stone">Reason sent: {a.rejectionReason}</p>
        {a.reapplyAfter && <p className="t-small text-stone">{first} can apply again from {longDate(a.reapplyAfter)}.</p>}
      </div>
    )
  }
  if (a.status === 'REVISION_REQUESTED') {
    return (
      <div className="stack" style={{ gap: 'var(--s-2)' }}>
        <p className="t-body">Waiting for {first} to resubmit.</p>
        <blockquote className="t-small revision-note">{a.revisionNote}</blockquote>
        {a.revisionDeadline && <p className="t-small text-stone">Deadline {longDate(a.revisionDeadline)}.</p>}
      </div>
    )
  }
  if (a.status === 'UNDER_REVIEW' && a.claimedBy && a.claimedBy !== actor.userId) {
    return <p className="t-body">{people.first(a.claimedBy)} is reviewing this application.</p>
  }

  return (
    <div className="stack" style={{ gap: 'var(--s-5)' }}>
      {can('START_REVIEW') && (
        <>
          <p className="t-body">Start the review to claim this application, so no other admin decides it at the same time.</p>
          <div>
            <Button onClick={() => run('start', 'START_REVIEW')} disabled={pending !== null}>
              {pending === 'start' ? 'Starting…' : 'Start review'}
            </Button>
          </div>
        </>
      )}

      {can('START_BACKGROUND_CHECK') && (
        <fieldset className="stack" style={{ gap: 'var(--s-2)' }}>
          <legend className="field-label">{check ? 'Run another background check' : 'Background check'}</legend>
          <label className="choice-inline t-small">
            <input type="radio" name="method" checked={method === 'MANUAL'} onChange={() => setMethod('MANUAL')} /> Check it ourselves
          </label>
          <label className="choice-inline t-small">
            <input type="radio" name="method" checked={method === 'PROVIDER'} onChange={() => setMethod('PROVIDER')} /> Send to the background-check provider
          </label>
          <div>
            <Button variant="quiet" onClick={() => run('check', 'START_BACKGROUND_CHECK', { method })} disabled={pending !== null}>
              {pending === 'check' ? 'Starting…' : 'Start background check'}
            </Button>
          </div>
        </fieldset>
      )}

      {can('RECORD_BACKGROUND_CHECK_RESULT') && (
        <div className="stack" style={{ gap: 'var(--s-2)' }}>
          <p className="field-label">Record the result of your check</p>
          <div className="row-actions">
            <Button variant="quiet" onClick={() => run('pass', 'RECORD_BACKGROUND_CHECK_RESULT', { passed: true })} disabled={pending !== null}>
              It passed
            </Button>
            <button type="button" className="text-button link t-small" onClick={() => run('fail', 'RECORD_BACKGROUND_CHECK_RESULT', { passed: false })} disabled={pending !== null}>
              It didn’t pass
            </button>
          </div>
        </div>
      )}

      {check?.status === 'PENDING' && check.method === 'PROVIDER' && (
        <aside className="demo-panel">
          <p className="t-small">
            <span className="demo-tag">Demo</span> The provider’s result arrives on its own in the live app. Choose it here.
          </p>
          <div className="demo-panel-actions t-small">
            <button type="button" className="text-button link" onClick={() => void api.recordProviderResult(actor, a.id, true).catch((err) => setError((err as Error).message))}>
              Provider: passed
            </button>
            <button type="button" className="text-button link" onClick={() => void api.recordProviderResult(actor, a.id, false).catch((err) => setError((err as Error).message))}>
              Provider: didn’t pass
            </button>
          </div>
        </aside>
      )}

      {can('APPROVE') ? (
        <div>
          <Button onClick={() => run('approve', 'APPROVE')} disabled={pending !== null}>
            {pending === 'approve' ? 'Approving…' : `Approve and verify ${first}`}
          </Button>
        </div>
      ) : (
        a.status === 'UNDER_REVIEW' && <p className="t-small text-stone">Approve becomes available once a background check has passed.</p>
      )}

      {can('REQUEST_REVISION') && (
        <Disclosure label="Ask for a revision">
          {(close) => (
            <form className="stack" style={{ gap: 'var(--s-3)' }} onSubmit={submitRevision}>
              <div className="field">
                <label className="field-label" htmlFor="rev-note">
                  What should {first} change?
                </label>
                <textarea id="rev-note" className="textarea" value={note} onChange={(e) => setNote(e.target.value)} />
              </div>
              <div className="field">
                <label className="field-label" htmlFor="rev-deadline">
                  Resubmit by
                </label>
                <input id="rev-deadline" className="field-input" type="date" value={deadline} onChange={(e) => setDeadline(e.target.value)} />
              </div>
              <div className="row-actions">
                <Button variant="quiet" type="submit" disabled={pending !== null}>
                  Send revision request
                </Button>
                <button
                  type="button"
                  className="text-button link t-small"
                  onClick={() => {
                    setError(null)
                    close()
                  }}
                >
                  Cancel
                </button>
              </div>
            </form>
          )}
        </Disclosure>
      )}

      {can('REJECT') && (
        <Disclosure label="Reject this application">
          {(close) => (
            <form className="stack" style={{ gap: 'var(--s-3)' }} onSubmit={submitReject}>
              <div className="field">
                <label className="field-label" htmlFor="rej-reason">
                  Reason, sent to {first}
                </label>
                <textarea id="rej-reason" className="textarea" value={reason} onChange={(e) => setReason(e.target.value)} />
              </div>
              <div className="field">
                <label className="field-label" htmlFor="rej-reapply">
                  Can apply again from
                </label>
                <input id="rej-reapply" className="field-input" type="date" value={reapplyAfter} onChange={(e) => setReapplyAfter(e.target.value)} />
              </div>
              <div className="row-actions">
                <Button variant="quiet" type="submit" disabled={pending !== null}>
                  Reject application
                </Button>
                <button
                  type="button"
                  className="text-button link t-small"
                  onClick={() => {
                    setError(null)
                    close()
                  }}
                >
                  Cancel
                </button>
              </div>
            </form>
          )}
        </Disclosure>
      )}

      {error && <p className="error-text">{error}</p>}
    </div>
  )
}

/** One application, reviewed by an admin (Verify Sitter Application, §3.2.3). */
export default function ApplicationReview() {
  const { id = '' } = useParams()
  const actor = useActor()
  const people = usePeople()
  const { data, error } = useApi(async () => {
    const application = await api.getApplication(actor, id)
    const profile = await api.getApplicantProfile(actor, application.sitterId)
    return { application, profile }
  }, [id, actor.userId])

  if (error) {
    return (
      <div className="centered-state">
        <h1 className="t-h2">This application isn’t here.</h1>
        <Link to="/admin" className="link">
          Back to the queue
        </Link>
      </div>
    )
  }
  if (!data) return <Loader label="Loading the application" />

  const { application: a, profile } = data
  const name = people.full(a.sitterId)
  const first = people.first(a.sitterId)
  const status = verificationStatusLabel[a.status]

  return (
    <>
      <div className="page-head">
        <Link to="/admin" className="link back-link">
          Verification queue
        </Link>
        <h1 className="t-h1">{name}</h1>
        <p className="t-body text-stone">Submitted {moment(a.submittedAt)}</p>
        <div className="chips">
          <StatusChip tone={status.tone}>{status.label}</StatusChip>
        </div>
      </div>

      <div className="split">
        <div className="stack">
          <section className="stack" style={{ gap: 'var(--s-3)' }} aria-labelledby="profile-title">
            <h2 id="profile-title" className="section-title">
              Profile
            </h2>
            {profile ? (
              <dl className="panel panel-pad summary-list">
                <div>
                  <dt>Area</dt>
                  <dd>
                    {DISTRICTS.find((d) => d.id === profile.districtId)?.name}, up to {profile.radiusKm} km away
                  </dd>
                </div>
                <div>
                  <dt>Nightly rate</dt>
                  <dd>{wholeMoney(profile.nightlyRate)}</dd>
                </div>
                <div>
                  <dt>Looks after</dt>
                  <dd>{profile.petTypes.map((p) => petTypeLabel[p]).join(', ')}</dd>
                </div>
                <div>
                  <dt>About</dt>
                  <dd>{profile.bio}</dd>
                </div>
                {profile.skills.length > 0 && (
                  <div>
                    <dt>Skills</dt>
                    <dd>{profile.skills.join(', ')}</dd>
                  </div>
                )}
              </dl>
            ) : (
              <p className="t-body text-stone">{first} hasn’t written a profile.</p>
            )}
          </section>

          <section className="stack" style={{ gap: 'var(--s-3)' }} aria-labelledby="docs-title">
            <h2 id="docs-title" className="section-title">
              Documents
            </h2>
            <ul className="list panel">
              {a.documents.map((d) => (
                <li key={d.kind} className="doc-slot">
                  <span>
                    {documentKindLabel[d.kind]}
                    <span className="t-small text-stone"> · {d.fileName}</span>
                  </span>
                  <button type="button" className="text-button link t-small" onClick={() => void api.openVerificationDocument(actor, a.id, d.kind)}>
                    Open
                  </button>
                </li>
              ))}
            </ul>
          </section>

          <section className="stack" style={{ gap: 'var(--s-3)' }} aria-labelledby="checks-title">
            <h2 id="checks-title" className="section-title">
              Background checks
            </h2>
            {a.backgroundChecks.length === 0 ? (
              <p className="t-body text-stone">None yet.</p>
            ) : (
              <ul className="list panel">
                {a.backgroundChecks.map((c) => (
                  <li key={c.id} className="doc-slot">
                    <span className="t-small">
                      {c.method === 'MANUAL' ? 'Checked by an admin' : 'Background-check provider'}, started {moment(c.startedAt)}
                    </span>
                    <StatusChip tone={backgroundCheckLabel[c.status].tone}>{backgroundCheckLabel[c.status].label}</StatusChip>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>

        <aside className="split-aside panel panel-pad stack" aria-labelledby="decision-title">
          <h2 id="decision-title" className="section-title">
            Decision
          </h2>
          <Decision a={a} first={first} />
        </aside>
      </div>
    </>
  )
}
