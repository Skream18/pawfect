import { Fragment, useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import { Link } from 'react-router-dom'
import { api, clock, type Actor } from '../api/client'
import { useApi } from '../api/useApi'
import { usePeople } from '../app/usePeople'
import { Button } from '../components/Button'
import { Loader } from '../components/Loader'
import { clockTime, dayHeading } from '../lib/format'
import { MessagesDemoPanel } from './MessagesDemoPanel'

const dayOf = (iso: string) => new Date(Date.parse(iso) + 8 * 3_600_000).toISOString().slice(0, 10)

interface Props {
  conversationId: string
  actor: Actor
  /** The inbox, for the back link on small screens. */
  backTo: string
}

export function ConversationThread({ conversationId, actor, backTo }: Props) {
  const people = usePeople()
  const isPawfect = conversationId === 'pawfect-updates'
  const isReviewInbox = conversationId.startsWith('review-updates:')
  const readOnly = isPawfect || isReviewInbox
  const { data: conversation, error: notFound } = useApi(() => api.getConversation(actor, conversationId), [conversationId])
  const { data: messages, error } = useApi(() => api.listDirectMessages(actor, conversationId), [conversationId])
  const [readError, setReadError] = useState('')
  const [draft, setDraft] = useState('')
  const [pending, setPending] = useState<string | null>(null)
  const [sendError, setSendError] = useState<string | null>(null)
  const body = useRef<HTMLDivElement>(null)

  // Reading the thread marks what the other person sent as read. The API ignores repeat calls.
  useEffect(() => {
    if (messages?.some((m) => m.fromUserId !== actor.userId)) void api.markConversationRead(actor, conversationId).then(() => setReadError(''), () => setReadError('Could not save read status. We will retry when messages refresh.'))
  }, [messages, actor, conversationId])

  useEffect(() => {
    if (body.current) body.current.scrollTop = body.current.scrollHeight
  }, [messages?.length, pending])

  if (notFound) {
    return (
      <div className="centered-state">
        <h2 className="t-h3">This conversation isn’t available.</h2>
        <Link to={backTo} className="link">
          Back to messages
        </Link>
      </div>
    )
  }

  const otherId = conversation?.otherUserId
  const otherFull = isPawfect ? 'Pawfect' : otherId ? people.full(otherId) : ''
  const other = isPawfect ? 'Pawfect' : otherId ? people.first(otherId) : ''

  const send = async (e?: FormEvent) => {
    e?.preventDefault()
    const text = draft.trim()
    if (!text || pending) return
    setPending(text)
    setDraft('')
    setSendError(null)
    try {
      await api.sendDirectMessage(actor, conversationId, text)
    } catch (err) {
      setDraft(text)
      setSendError((err as Error).message)
    } finally {
      setPending(null)
    }
  }

  const onKeyDown = (e: KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault()
      void send()
    }
  }

  return (
    <div className="stack" style={{ gap: 'var(--s-5)' }}>
      <section className="thread chat dm" aria-label={other ? `Conversation with ${otherFull}` : 'Conversation'}>
        <div className="thread-head dm-head">
          <Link to={backTo} className="link back-link inbox-back">
            All messages
          </Link>
          <div className="dm-head-row">
            <div>
              <h2 className="t-body font-semibold">{otherFull || ' '}</h2>
              <p className="t-small text-stone">
                {isReviewInbox ? 'Automatic review updates shared between the pet owner and sitter.' : isPawfect ? 'Official account and report updates from Pawfect.' : `${actor.role === 'OWNER' ? 'Verified sitter' : 'Pet owner'}. Phone numbers and addresses stay private.`}
              </p>
            </div>
            {!isPawfect && actor.role === 'OWNER' && otherId && (
              <div className="row-actions t-small">
                <Link to={`/owner/sitters/${otherId}`} className="link">
                  View profile
                </Link>
                <Link to={`/owner/sitters/${otherId}/request`} className="link">
                  Request a booking
                </Link>
              </div>
            )}
          </div>
        </div>
        <div ref={body} className="thread-body" aria-live="polite">
          {readError && <p className="error-text" role="alert">{readError}</p>}
          {error && <p className="error-text">Messages didn’t load. {error.message}</p>}
          {!messages && !error && <Loader variant="inline" label="Loading messages" />}
          {messages?.length === 0 && !pending && (
            <p className="dm-start t-small text-stone">
              Say hello to {other}. Ask about your pet’s routine, their home, or anything else before you book.
            </p>
          )}
          {messages?.map((m, i) => {
            const own = m.fromUserId === actor.userId
            const newDay = i === 0 || dayOf(messages[i - 1].sentAt) !== dayOf(m.sentAt)
            return (
              <Fragment key={m.id}>
                {newDay && (
                  <p className="dm-day t-micro text-stone">
                    <span>{dayHeading(m.sentAt, clock.now())}</span>
                  </p>
                )}
                <div className={`chat-msg ${own ? 'chat-msg-own' : ''}`}>
                  {m.automaticReview && <span className="t-micro text-stone">Automatic review update</span>}
                  <p className={`bubble ${own ? 'bubble-own' : ''}`} style={isPawfect || m.automaticReview ? {whiteSpace: 'pre-wrap'} : undefined}>{m.text}</p>
                  <time dateTime={m.sentAt} className="t-micro text-stone">
                    {clockTime(m.sentAt)}
                  </time>
                </div>
              </Fragment>
            )
          })}
          {pending && (
            <div className="chat-msg chat-msg-own dm-pending">
              <p className="bubble bubble-own">{pending}</p>
              <span className="t-micro text-stone">Sending…</span>
            </div>
          )}
        </div>
        {!readOnly && <form className="composer" onSubmit={send}>
          <label className="sr-only" htmlFor={`dm-${conversationId}`}>
            Message to {otherFull}
          </label>
          <textarea
            id={`dm-${conversationId}`}
            className="textarea"
            placeholder={other ? `Write to ${other}` : 'Write a message'}
            value={draft}
            maxLength={2000}
            onChange={(e) => setDraft(e.target.value)}
            onKeyDown={onKeyDown}
          />
          {sendError && <p className="error-text">{sendError}</p>}
          <div className="composer-actions">
            <span className="t-micro text-stone">Enter to send, Shift and Enter for a new line</span>
            <Button variant="quiet" type="submit" disabled={!!pending || !draft.trim()}>
              Send message
            </Button>
          </div>
        </form>}
        {readOnly && <p className="panel-pad t-small text-stone">This is an automated notification inbox. Replies are unavailable.</p>}
      </section>
      {!readOnly && conversation && <MessagesDemoPanel conversation={conversation} actor={actor} />}
    </div>
  )
}
