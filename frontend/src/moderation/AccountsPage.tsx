import { useState } from 'react'
import { Link } from 'react-router-dom'
import { moderation, moderationAvailable } from './client'
import { useApi } from '../api/useApi'
import { useActor } from '../app/useActor'
import { Loader } from '../components/Loader'
export default function AccountsPage() {
  const actor = useActor()
  const { data, error } = useApi(() => moderation.accounts(actor), [actor.userId])
  const [busy, setBusy] = useState<string | null>(null)
  const [problem, setProblem] = useState<string | null>(null)
  if (!moderationAvailable) return <p>Account history is not connected yet. Its backend endpoints are being built.</p>
  if (error) return <p className="error-text" role="alert">{error.message}</p>
  if (!data) return <Loader label="Loading accounts" />
  async function remove(id: string, name: string) {
    if (!window.confirm(`Delete ${name}'s account and everything attached to it (profile, bookings, chats, reviews, reports)? This cannot be undone.`)) return
    setBusy(id); setProblem(null)
    try { await moderation.deleteAccount(actor, id) }
    catch (e) { setProblem(e instanceof Error ? e.message : 'The account could not be deleted.') }
    finally { setBusy(null) }
  }
  return <div className="stack"><div className="page-head"><h1 className="t-h1">Account histories</h1><p className="t-body text-stone">Inspect available server records and moderation history for an account, or delete an account everywhere.</p></div>{problem && <p className="error-text" role="alert">{problem}</p>}<ul className="list panel">{data.map(person => <li key={person.id} style={{display: 'flex', alignItems: 'center', gap: 12}}><Link className="list-row" style={{flex: 1}} to={`/admin/accounts/${encodeURIComponent(person.id)}`}><span className="list-row-title">{person.name}</span><span>{person.suspended ? 'Suspended' : 'Active'}</span></Link>{person.id !== actor.userId && <button type="button" className="btn btn-quiet" disabled={busy === person.id} onClick={() => remove(person.id, person.name)}>{busy === person.id ? 'Deleting…' : 'Delete'}</button>}</li>)}</ul></div>
}
