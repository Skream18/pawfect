import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { moderation, moderationAvailable } from './mock'
import { useActor } from '../app/useActor'
import { useApi } from '../api/useApi'
import { Loader } from '../components/Loader'
import { moment } from '../lib/format'
import type { ActivityKind } from './history'
const kinds: ActivityKind[] = ['BOOKING', 'PAYMENT', 'REVIEW', 'REPORT', 'MESSAGE', 'VERIFICATION']
export default function AccountHistoryPage() {
  const { id = '' } = useParams()
  const actor = useActor()
  const [filter, setFilter] = useState<ActivityKind | ''>('')
  const { data, error } = useApi(() => moderation.history(actor, id), [actor.userId, id])
  if (!moderationAvailable) return <p>Account history is not connected yet. Its backend endpoints are being built.</p>
  if (error) return <p className="error-text" role="alert">{error.message}</p>
  if (!data) return <Loader label="Loading account history" />
  const activities = data.activities.filter(event => !filter || event.kind === filter)
  return <div className="stack">
    <Link className="link" to="/admin/reports">Back to report investigations</Link>
    <div className="page-head"><h1 className="t-h1">{data.person.name}: account history</h1><p className="t-body text-stone">{data.role} | {data.suspended ? 'Suspended' : 'Active'} | {data.bookingCount} bookings | {data.activities.length} recorded events</p></div>
    <p className="t-small text-stone">All activity available in this browser, newest first. Earlier profile edits and sign-ins were not logged and cannot be reconstructed. Booking and payment statuses show their current state.</p>
    <label className="field">Filter activity<select className="input" value={filter} onChange={e => setFilter(e.target.value as ActivityKind | '')}><option value="">All activity</option>{kinds.map(kind => <option key={kind} value={kind}>{kind.toLowerCase()}</option>)}</select></label>
    <p role="status" className="t-small">Showing {activities.length} events</p>
    {activities.length ? <ol className="list panel">{activities.map(event => <li key={event.id} className="panel-pad stack" style={{ gap: 'var(--s-2)', overflowWrap: 'anywhere' }}><p className="t-small text-stone"><time dateTime={event.at}>{moment(event.at)}</time> | {event.kind.toLowerCase()}</p><h2 className="section-title">{event.title}</h2><p className="t-body" style={{ whiteSpace: 'pre-wrap' }}>{event.details}</p></li>)}</ol> : <p className="panel panel-pad">No activity for this filter.</p>}
  </div>
}
