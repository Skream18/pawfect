import { Link, NavLink, useParams } from 'react-router-dom'
import { api, clock } from '../api/client'
import type { ConversationView } from '../api/provisional'
import { useApi } from '../api/useApi'
import { useActor } from '../app/useActor'
import { usePeople } from '../app/usePeople'
import { Loader } from '../components/Loader'
import { Photo } from '../components/Photo'
import { inboxTime } from '../lib/format'
import { ConversationThread } from './ConversationThread'

function ConversationRow({ c, to, mine }: { c: ConversationView; to: string; mine: boolean }) {
  const people = usePeople()
  const name = c.otherUserId === 'pawfect' ? 'Pawfect' : people.full(c.otherUserId)
  const unread = c.unreadCount > 0
  return (
    <NavLink to={to} className="inbox-row" data-unread={unread}>
      <Photo ratio="1/1" alt="" initial={name.charAt(0)} className="avatar" />
      <span className="inbox-row-body">
        <span className="inbox-row-top">
          <span className="inbox-name">{name}</span>
          <time dateTime={c.updatedAt} className="t-micro text-stone">
            {inboxTime(c.updatedAt, clock.now())}
          </time>
        </span>
        <span className="inbox-snippet t-small">
          {mine && 'You: '}
          {c.lastMessage?.text}
        </span>
      </span>
      {unread && (
        <span className="count-badge">
          {c.unreadCount}
          <span className="sr-only"> unread</span>
        </span>
      )}
    </NavLink>
  )
}

/** Direct messages between pet owners and sitters, for both sides. */
export default function MessagesPage() {
  const actor = useActor()
  const { conversationId } = useParams()
  const { data: conversations, error } = useApi(() => api.listConversations(actor), [actor.userId])
  const base = actor.role === 'OWNER' ? '/owner/messages' : '/sitter/messages'

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Messages</h1>
      </div>
      <div className="inbox" data-open={conversationId ? 'thread' : 'list'}>
        <section className="inbox-list panel" aria-label="Conversations">
          {error && <p className="error-text panel-pad">Conversations didn’t load. {error.message}</p>}
          {!conversations && !error && <Loader variant="inline" label="Loading conversations" />}
          {conversations?.length === 0 &&
            (actor.role === 'OWNER' ? (
              <div className="inbox-none">
                <p className="t-body">No messages yet.</p>
                <p className="t-small text-stone">Have a question before you book? Open a sitter’s profile and message them.</p>
                <Link to="/owner/search" className="link t-small">
                  Find a sitter
                </Link>
              </div>
            ) : (
              <div className="inbox-none">
                <p className="t-body">No messages yet.</p>
                <p className="t-small text-stone">Pet owners can message you from your profile. Their questions show up here.</p>
              </div>
            ))}
          {conversations && conversations.length > 0 && (
            <ul className="list">
              {conversations.map((c) => (
                <li key={c.id}>
                  <ConversationRow c={c} to={`${base}/${c.id}`} mine={c.lastMessage?.fromUserId === actor.userId} />
                </li>
              ))}
            </ul>
          )}
        </section>
        <div className="inbox-thread">
          {conversationId ? (
            <ConversationThread key={conversationId} conversationId={conversationId} actor={actor} backTo={base} />
          ) : (
            conversations &&
            conversations.length > 0 && <p className="inbox-pick t-body text-stone">Choose a conversation to read it.</p>
          )}
        </div>
      </div>
    </>
  )
}
