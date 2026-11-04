import { Link } from 'react-router-dom'
import { moderation, moderationAvailable } from './client'
import { useApi } from '../api/useApi'
import { useActor } from '../app/useActor'
import { Loader } from '../components/Loader'
export default function AccountsPage() {
  const actor = useActor()
  const { data, error } = useApi(() => moderation.accounts(actor), [actor.userId])
  if (!moderationAvailable) return <p>Account history is not connected yet. Its backend endpoints are being built.</p>
  if (error) return <p className="error-text" role="alert">{error.message}</p>
  if (!data) return <Loader label="Loading accounts" />
  return <div className="stack"><div className="page-head"><h1 className="t-h1">Account histories</h1><p className="t-body text-stone">Inspect available server records and moderation history for an account.</p></div><ul className="list panel">{data.map(person => <li key={person.id}><Link className="list-row" to={`/admin/accounts/${encodeURIComponent(person.id)}`}><span className="list-row-title">{person.name}</span><span>{person.suspended ? 'Suspended' : 'Active'}</span></Link></li>)}</ul></div>
}
