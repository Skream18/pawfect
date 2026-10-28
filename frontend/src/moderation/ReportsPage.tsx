import { ReportUpdates } from './ReportUpdates'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { EvidenceList } from './EvidenceList'
import { useApi } from '../api/useApi'
import { useActor } from '../app/useActor'
import { usePeople } from '../app/usePeople'
import { Button } from '../components/Button'
import { Loader } from '../components/Loader'
import { moment } from '../lib/format'
import { moderation, moderationAvailable } from './client'
import { reportReasons, type Report, type Resolution } from './types'

function ReportCard({ report }: { report: Report }) {
  const actor = useActor()
  const people = usePeople()
  const [resolution, setResolution] = useState<Resolution>('DISMISS')
  const [remove, setRemove] = useState(false)
  const [decision, setDecision] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const admin = actor.role === 'ADMIN'
  async function resolve(e: FormEvent) {
    e.preventDefault(); if (busy) return
    setBusy(true); setError('')
    try { await moderation.resolve(actor, report.id, resolution, decision, resolution === 'REMOVE_REVIEW' || remove) }
    catch (e) { setError((e as Error).message) }
    finally { setBusy(false) }
  }
  return <article className="panel panel-pad stack">
    <h2 className="section-title">{reportReasons[report.reason]}: {report.targetName}</h2>
    <p className="t-small text-stone">{admin ? `Reported by ${report.reporterName}. ` : ''}{moment(report.createdAt)} ? {report.status === 'PENDING' ? 'Awaiting investigation' : 'Resolved'}</p>
    {report.reviewId && <blockquote className="t-body">Review: {report.rating} out of 5 stars{report.reviewText ? ` ? ${report.reviewText}` : ' (no comment)'}</blockquote>}
    <p className="t-body" style={{ whiteSpace: 'pre-wrap' }}>{report.details}</p>
    {report.reportedUserId === actor.userId && !admin && <p className="t-small text-stone">The reporter's identity and private evidence are confidential. A pending report does not mean a violation has been established.</p>}
    <p className="t-small text-stone">Report reference: {report.id}</p>
    <EvidenceList files={report.evidence ?? []} />
    <ReportUpdates report={report} />
    {admin && <div className="chips">{report.reportedUserId && <Link className="link" to={`/admin/accounts/${encodeURIComponent(report.reportedUserId)}`}>View reported account history</Link>}<Link className="link" to={`/admin/accounts/${encodeURIComponent(report.reporterId)}`}>View reporter history</Link></div>}
    {admin && <p className="t-small text-stone">Recent resolved investigations for this account (up to 5):</p>}
    {admin && <History userId={report.reportedUserId} excludeId={report.id} />}
    {report.status === 'RESOLVED' ? <div role="status"><p>{report.reviewRemoved ? 'Review removed. ' : ''}{report.resolution === 'WARN' ? 'Warning issued.' : report.resolution === 'SUSPEND' ? 'Account suspended.' : 'No account sanction.'}</p><p style={{ whiteSpace: 'pre-wrap' }}>{report.decision}</p><p className="t-small text-stone">Resolved {report.resolvedAt && moment(report.resolvedAt)}{admin && report.resolvedBy ? ` by ${people.full(report.resolvedBy)}` : ''}</p></div> : admin && <form className="stack" onSubmit={resolve} aria-label={`Resolve report about ${report.targetName}`}>
      <label className="field">Outcome<select className="input" value={resolution} onChange={e => { setResolution(e.target.value as Resolution); setRemove(false) }}><option value="DISMISS">Dismiss: no violation found</option>{report.reviewId && <option value="REMOVE_REVIEW">Remove violating review</option>}<option value="WARN" disabled={!report.reportedUserId}>Issue warning</option><option value="SUSPEND" disabled={!report.reportedUserId}>Suspend account</option></select></label>
      {!report.reportedUserId && <p className="t-small text-stone">This historical sample review has no linked account. You can remove the content, but cannot sanction an account.</p>}
      {report.reviewId && resolution !== 'DISMISS' && resolution !== 'REMOVE_REVIEW' && <label><input type="checkbox" checked={remove} onChange={e => setRemove(e.target.checked)} /> Remove this review from public display and ratings</label>}
      <label className="field">Decision and explanation<textarea className="textarea" required maxLength={2000} value={decision} onChange={e => setDecision(e.target.value)} /></label>
      <p className="t-small text-stone">{remove ? 'The review will be hidden and its rating excluded. ' : ''}{resolution === 'SUSPEND' ? 'The account will lose access to app features in this demo. ' : ''}Both parties receive an in-app outcome message and a queued email notification.</p>
      {error && <p role="alert" className="error-text">{error}</p>}
      <Button type="submit" disabled={busy}>{busy ? 'Saving...' : remove || resolution !== 'DISMISS' ? 'Apply decision and resolve' : 'Dismiss report'}</Button>
    </form>}
  </article>
}
function History({ userId, excludeId }: { userId?: string; excludeId: string }) {
  const [open,setOpen]=useState(false)
  return <div className="stack"><button type="button" className="text-button link" aria-expanded={open} onClick={()=>setOpen(!open)}>{open?'Hide recent decisions':'Show recent decisions'}</button>{open&&<HistoryBody userId={userId} excludeId={excludeId}/>}</div>
}
function HistoryBody({ userId, excludeId }: { userId?: string; excludeId: string }) {
  const actor = useActor()
  const { data, error } = useApi(() => userId ? moderation.page(actor,'RESOLVED',0,5,userId) : Promise.resolve(null), [actor.userId,userId])
  if (error) return <p className="error-text" role="alert">{error.message}</p>
  if (!data && userId) return <p role="status">Loading recent decisions...</p>
  const previous = userId ? (data?.items ?? []).filter(r => r.reportedUserId === userId && r.id !== excludeId && r.status === 'RESOLVED') : []
  return previous.length ? <ul className="list">{previous.map(r => <li key={r.id} className="t-small">{reportReasons[r.reason]} ? {r.reviewRemoved ? 'Review removed. ' : ''}{r.resolution}. {r.decision}</li>)}</ul> : <p className="t-small text-stone">{userId ? 'No previous resolved reports.' : 'No linked account history.'}</p>
}
export default function ReportsPage() {
  const actor = useActor()
  const [tab, setTab] = useState<'PENDING'|'RESOLVED'>('PENDING')
  const [page,setPage]=useState(0)
  const { data, error } = useApi(() => moderation.page(actor,tab,page), [actor.userId,tab,page])
  if (!moderationAvailable) return <p>Reporting is not connected yet. Its backend endpoints are being built.</p>
  if (error) return <p role="alert" className="error-text">{error.message}</p>
  if (!data) return <Loader label="Loading reports" />
  const reports = data.items
  return <div className="stack"><div className="page-head"><h1 className="t-h1">{actor.role === 'ADMIN' ? 'Report investigations' : 'My reports'}</h1><p className="t-body text-stone">{actor.role === 'ADMIN' ? 'Investigate reported content and user conduct, then record an outcome.' : 'Follow reports you submitted or that involve you, and read each investigation outcome.'}</p></div>
    <div className="chips" role="group" aria-label="Report status">{(['PENDING','RESOLVED'] as const).map(status => <Button key={status} variant={tab === status ? 'primary' : 'quiet'} aria-pressed={tab === status} onClick={() => {setTab(status);setPage(0)}}>{status === 'PENDING' ? 'Pending' : 'Resolved'} ({status === 'PENDING' ? data.pendingCount : data.resolvedCount})</Button>)}</div>
    {reports.length ? reports.map(r => <ReportCard key={r.id} report={r} />) : <p className="panel panel-pad">No {tab.toLowerCase()} reports.</p>}
    <div className="chips"><Button variant="quiet" disabled={page===0} onClick={()=>setPage(page-1)}>Previous</Button><span className="t-small">Page {page+1}</span><Button variant="quiet" disabled={!data.hasNext} onClick={()=>setPage(page+1)}>Next</Button></div>
  </div>
}
