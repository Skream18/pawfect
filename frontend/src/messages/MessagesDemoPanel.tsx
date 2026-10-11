import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { api, type Actor } from '../api/client'
import type { ConversationView } from '../api/provisional'
import { usePeople } from '../app/usePeople'
import { useViewAs } from '../viewAs/context'
import { PERSONAS } from '../viewAs/personas'

// TEMPORARY: lets one person write the other side of a conversation in the demo. Delete with the mock server.
export function MessagesDemoPanel({ conversation, actor }: { conversation: ConversationView; actor: Actor }) {
  const people = usePeople()
  const navigate = useNavigate()
  const { setViewAsRole } = useViewAs()
  const [reply, setReply] = useState('')
  const [error, setError] = useState<string | null>(null)

  const otherRole = actor.role === 'OWNER' ? 'SITTER' : 'OWNER'
  const other: Actor = { role: otherRole, userId: conversation.otherUserId }
  const name = people.first(other.userId)
  const persona = PERSONAS.find((p) => p.role === otherRole && p.userId === other.userId)

  const send = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    try {
      await api.sendDirectMessage(other, conversation.id, reply)
      setReply('')
    } catch (err) {
      setError((err as Error).message)
    }
  }

  const switchSides = () => {
    if (!persona) return
    setViewAsRole(persona)
    navigate(`/${otherRole === 'OWNER' ? 'owner' : 'sitter'}/messages/${conversation.id}`)
  }

  return (
    <aside className="demo-panel" aria-label="Demo controls for this conversation">
      <p className="t-small">
        <span className="demo-tag">Demo</span> {name} isn’t real. Reply as them here
        {persona ? ', or switch to their side to see the conversation as they do.' : '.'} Messages also update live
        between two browser tabs.
      </p>
      <form className="demo-reply t-small" onSubmit={send}>
        <label className="sr-only" htmlFor={`demo-reply-${conversation.id}`}>
          Reply as {name}
        </label>
        <input
          id={`demo-reply-${conversation.id}`}
          className="field-input"
          placeholder={`Reply as ${name}`}
          value={reply}
          onChange={(e) => setReply(e.target.value)}
        />
        <button type="submit" className="text-button link" disabled={!reply.trim()}>
          Send as {name}
        </button>
      </form>
      {error && <p className="error-text">{error}</p>}
      {persona && (
        <div className="demo-panel-actions t-small">
          <button type="button" className="text-button link" onClick={switchSides}>
            Switch to {name}’s view
          </button>
        </div>
      )}
    </aside>
  )
}
