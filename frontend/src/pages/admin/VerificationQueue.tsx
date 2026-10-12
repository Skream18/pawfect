import { Link } from 'react-router-dom'
import { api } from '../../api/client'
import { backgroundCheckLabel, verificationStatusLabel } from '../../api/labels'
import type { VerificationApplicationView } from '../../api/types'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { usePeople } from '../../app/usePeople'
import { Loader } from '../../components/Loader'
import { Photo } from '../../components/Photo'
import { StatusChip } from '../../components/StatusChip'
import { moment } from '../../lib/format'

const GROUPS: { title: string; empty: string; test: (a: VerificationApplicationView) => boolean }[] = [
  { title: 'Waiting for review', empty: 'Nothing new. Every submitted application has been picked up.', test: (a) => a.status === 'SUBMITTED' },
  { title: 'In review', empty: 'No applications are being reviewed right now.', test: (a) => a.status === 'UNDER_REVIEW' },
  { title: 'Waiting on the sitter', empty: 'No revision requests are open.', test: (a) => a.status === 'REVISION_REQUESTED' },
  { title: 'Decided', empty: 'No decisions yet.', test: (a) => a.status === 'APPROVED' || a.status === 'REJECTED' },
]

function Row({ a }: { a: VerificationApplicationView }) {
  const actor = useActor()
  const people = usePeople()
  const status = verificationStatusLabel[a.status]
  const check = a.backgroundChecks[a.backgroundChecks.length - 1]
  const claim =
    a.status === 'UNDER_REVIEW' && a.claimedBy
      ? a.claimedBy === actor.userId
        ? 'You’re reviewing this.'
        : `${people.first(a.claimedBy)} is reviewing this.`
      : null

  return (
    <Link to={`/admin/applications/${a.id}`} className="list-row">
      <Photo ratio="1/1" alt="" initial={people.full(a.sitterId).charAt(0)} className="avatar" />
      <span className="list-row-body">
        <span className="list-row-top">
          <span className="list-row-title">{people.full(a.sitterId)}</span>
          <span className="chips">
            <StatusChip tone={status.tone}>{status.label}</StatusChip>
            {check && a.status !== 'APPROVED' && (
              <StatusChip tone={backgroundCheckLabel[check.status].tone}>{backgroundCheckLabel[check.status].label}</StatusChip>
            )}
          </span>
        </span>
        <span className="t-small text-stone">
          {a.status === 'APPROVED' || a.status === 'REJECTED'
            ? `Decided ${a.decidedAt ? moment(a.decidedAt) : ''}`
            : `Submitted ${moment(a.submittedAt)}`}
          , {a.documents.length} document{a.documents.length === 1 ? '' : 's'}
        </span>
        {claim && <span className="t-small">{claim}</span>}
      </span>
    </Link>
  )
}

/** The admin's verification queue (Verify Sitter Application, §3.2.3). */
export default function VerificationQueue() {
  const actor = useActor()
  const { data, error } = useApi(() => api.listApplications(actor), [actor.userId])

  if (error) return <p className="error-text">The queue didn’t load. {error.message}</p>
  if (!data) return <Loader label="Loading the verification queue" />

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Verification queue</h1>
        <p className="t-body text-stone">
          Sitters appear in search only once you approve them. Approval needs a background check that has passed.
        </p>
      </div>

      <div className="stack" style={{ gap: 'var(--s-8)' }}>
        {GROUPS.map((g) => {
          const items = data.filter(g.test)
          const ordered = g.title === 'Decided' ? [...items].reverse() : items
          return (
            <section key={g.title} aria-labelledby={`q-${g.title}`} className="stack" style={{ gap: 'var(--s-3)' }}>
              <h2 id={`q-${g.title}`} className="section-title">
                {g.title} <span className="text-stone num">{items.length}</span>
              </h2>
              {items.length === 0 ? (
                <p className="t-body text-stone">{g.empty}</p>
              ) : (
                <ul className="list panel">
                  {ordered.map((a) => (
                    <li key={a.id}>
                      <Row a={a} />
                    </li>
                  ))}
                </ul>
              )}
            </section>
          )
        })}
      </div>
    </>
  )
}
