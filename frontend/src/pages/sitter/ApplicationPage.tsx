import { Link } from 'react-router-dom'
import { api } from '../../api/client'
import { backgroundCheckLabel, documentKindLabel, verificationStatusLabel } from '../../api/labels'
import type { VerificationApplicationView } from '../../api/types'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { Loader } from '../../components/Loader'
import { StatusChip } from '../../components/StatusChip'
import { StopIcon } from '../../components/icons'
import { longDate, moment } from '../../lib/format'
import { AdminDemoPanel } from '../../sitter/AdminDemoPanel'
import { DocumentsForm } from '../../sitter/DocumentsForm'

const STEPS = ['Your profile', 'Documents', 'Review', 'Verified']

function stepOf(hasProfile: boolean, a: VerificationApplicationView | null) {
  if (!hasProfile) return 0
  if (!a) return 1
  if (a.status === 'REVISION_REQUESTED') return 1
  if (a.status === 'APPROVED') return 3
  return 2
}

function Steps({ step, rejected }: { step: number; rejected: boolean }) {
  const shown = rejected ? STEPS.slice(0, 3) : STEPS
  return (
    <ol className="timeline" aria-label="Application progress">
      {shown.map((label, i) => {
        const state = rejected ? (i < 2 ? 'done' : 'ended') : i < step ? 'done' : i === step ? 'current' : 'upcoming'
        return (
          <li key={label} className="timeline-step" data-state={state} aria-current={state === 'current' || state === 'ended' ? 'step' : undefined}>
            <span className="timeline-num num">{state === 'ended' ? <StopIcon size={20} /> : i + 1}</span>
            <span className="timeline-label t-small">{state === 'ended' ? 'Not approved' : label}</span>
          </li>
        )
      })}
    </ol>
  )
}

function Status({ a }: { a: VerificationApplicationView }) {
  const check = a.backgroundChecks[a.backgroundChecks.length - 1]
  switch (a.status) {
    case 'SUBMITTED':
      return (
        <div className="note note-pending">
          <p className="t-body">Submitted {moment(a.submittedAt)}. A Pawfect admin reviews documents within 3 working days.</p>
          <p className="t-small text-stone">You’ll get a message here and by email when there’s news.</p>
        </div>
      )
    case 'UNDER_REVIEW':
      return (
        <div className="note note-pending stack" style={{ gap: 'var(--s-2)' }}>
          <p className="t-body">An admin is reviewing your documents now.</p>
          <p className="t-small text-stone">
            {check ? 'Your background check is part of the review.' : 'A background check comes next. You don’t need to do anything.'}
          </p>
          {check && (
            <div>
              <StatusChip tone={backgroundCheckLabel[check.status].tone}>{backgroundCheckLabel[check.status].label}</StatusChip>
            </div>
          )}
        </div>
      )
    case 'REVISION_REQUESTED':
      return (
        <div className="note note-pending stack" style={{ gap: 'var(--s-2)' }}>
          <p className="t-body">An admin asked for a change before they can decide:</p>
          <blockquote className="t-body revision-note">{a.revisionNote}</blockquote>
          {a.revisionDeadline && <p className="t-small text-stone">Please resubmit by {longDate(a.revisionDeadline)}.</p>}
        </div>
      )
    case 'APPROVED':
      return (
        <div className="note stack" style={{ gap: 'var(--s-3)' }}>
          <p className="t-body">You’re verified. Owners can find you in search, with a Verified mark on your profile.</p>
          <div>
            <Link to="/sitter" className="btn btn-primary">
              See your requests
            </Link>
          </div>
        </div>
      )
    case 'REJECTED':
      return (
        <div className="note note-stop stack" style={{ gap: 'var(--s-2)' }}>
          <p className="t-body">{a.rejectionReason}</p>
          {a.reapplyAfter && <p className="t-small text-stone">You can apply again from {longDate(a.reapplyAfter)}.</p>}
        </div>
      )
  }
}

/** Submit Verification Documents (§3.2.2) and follow the review (§3.2.3) through all five states. */
export default function ApplicationPage() {
  const actor = useActor()
  const { data, error } = useApi(async () => {
    const [profile, application] = await Promise.all([api.getMySitterProfile(actor), api.getMyApplication(actor)])
    return { profile, application }
  }, [actor.userId])

  if (error) return <p className="error-text">Your application didn’t load. {error.message}</p>
  if (!data) return <Loader label="Loading your application" />

  const { profile, application: a } = data
  const status = a ? verificationStatusLabel[a.status] : null

  return (
    <div className="form-column">
      <div className="page-head">
        <h1 className="t-h1">{a ? 'Your application' : 'Become a Pawfect sitter'}</h1>
        <p className="t-body text-stone">
          Every sitter is checked before owners can find them: your profile, photo ID, proof of address and a background check.
        </p>
        {status && (
          <div>
            <StatusChip tone={status.tone}>{status.label}</StatusChip>
          </div>
        )}
      </div>

      <div className="stack">
        <Steps step={stepOf(!!profile, a)} rejected={a?.status === 'REJECTED'} />

        {!profile && (
          <div className="note stack" style={{ gap: 'var(--s-3)' }}>
            <p className="t-body">Start with your profile: where you live, what you charge and which pets you look after.</p>
            <div>
              <Link to="/sitter/profile" className="btn btn-primary">
                Write your profile
              </Link>
            </div>
          </div>
        )}

        {profile && !a && (
          <section className="stack" aria-labelledby="docs-title">
            <h2 id="docs-title" className="section-title">
              Upload your documents
            </h2>
            <DocumentsForm mode="submit" onSubmit={(files) => api.submitApplication(actor, files).then(() => undefined)} />
          </section>
        )}

        {a && <Status a={a} />}

        {a?.status === 'REVISION_REQUESTED' && a.allowedActions.includes('RESUBMIT') && (
          <section className="stack" aria-labelledby="resubmit-title">
            <h2 id="resubmit-title" className="section-title">
              Upload a corrected document
            </h2>
            <DocumentsForm
              mode="resubmit"
              onSubmit={(files) => api.applicationAction(actor, a.id, 'RESUBMIT', files).then(() => undefined)}
            />
          </section>
        )}

        {a && (
          <section className="stack" style={{ gap: 'var(--s-2)' }} aria-labelledby="sent-title">
            <h2 id="sent-title" className="section-title">
              Documents you’ve sent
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
        )}

        {profile && (
          <p className="t-small">
            <Link to="/sitter/profile" className="link-inline">
              Edit your profile
            </Link>
          </p>
        )}

        {a && a.status !== 'APPROVED' && a.status !== 'REJECTED' && <AdminDemoPanel application={a} />}
      </div>
    </div>
  )
}
