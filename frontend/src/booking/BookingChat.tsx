import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import { api, type Actor } from '../api/client'
import type { Message } from '../api/provisional'
import type { BookingView } from '../api/types'
import { useApi } from '../api/useApi'
import { Button } from '../components/Button'
import { Loader } from '../components/Loader'
import { Photo } from '../components/Photo'
import { moment } from '../lib/format'

interface Props {
  booking: BookingView
  actor: Actor
  otherName: string
}

function MessageItem({ message, own }: { message: Message; own: boolean }) {
  const when = <span className="t-micro text-stone">{moment(message.sentAt)}</span>

  if (message.kind === 'SYSTEM') {
    return (
      <div className="chat-msg">
        <p className="chat-system">{message.text}</p>
        {when}
      </div>
    )
  }

  const media = message.media
  return (
    <div className={`chat-msg ${own ? 'chat-msg-own' : ''}`}>
      {media ? (
        <div className={`bubble bubble-photo ${own ? 'bubble-own' : ''}`}>
          <div className="video-still">
            <Photo name={media.name} widths={media.widths} ratio="3/2" sizes="360px" alt={media.alt} />
            {message.kind === 'VIDEO' && (
              <span className="video-badge t-micro">Video, 0:{String(media.durationSeconds ?? 0).padStart(2, '0')}</span>
            )}
          </div>
          {message.text && <p className="bubble-caption">{message.text}</p>}
        </div>
      ) : (
        <p className={`bubble ${own ? 'bubble-own' : ''}`}>{message.text}</p>
      )}
      {when}
    </div>
  )
}

/** Booking-scoped chat for both sides (§3.4). Contact details never appear; it locks once the booking ends. */
export function BookingChat({ booking, actor, otherName }: Props) {
  const { data: messages, error } = useApi(() => api.listMessages(actor, booking.id), [booking.id, actor.userId])
  const [draft, setDraft] = useState('')
  const [sending, setSending] = useState(false)
  const [sendError, setSendError] = useState<string | null>(null)
  const body = useRef<HTMLDivElement>(null)

  const canSend = booking.allowedActions.includes('SEND_MESSAGE')
  const canSendPhoto = booking.allowedActions.includes('SEND_PHOTO_UPDATE')

  const locked = booking.paymentSummary !== 'PAID'
  const isOwner = actor.role === 'OWNER'
  const waitingNote =
    booking.status === 'PENDING'
      ? isOwner
        ? `Chat opens once ${otherName} accepts and you pay.`
        : `Chat opens once you accept and ${otherName} pays.`
      : isOwner
        ? 'Chat opens once you pay for this booking.'
        : `Chat opens once ${otherName} pays.`

  useEffect(() => {
    if (body.current) body.current.scrollTop = body.current.scrollHeight
  }, [messages?.length])

  const send = async (e?: FormEvent) => {
    e?.preventDefault()
    if (locked || !draft.trim()) return
    setSending(true)
    setSendError(null)
    try {
      await api.sendMessage(actor, booking.id, draft)
      setDraft('')
    } catch (err) {
      setSendError((err as Error).message)
    } finally {
      setSending(false)
    }
  }

  const sendPhoto = async () => {
    setSending(true)
    setSendError(null)
    try {
      await api.bookingAction(actor, booking.id, 'SEND_PHOTO_UPDATE')
    } catch (err) {
      setSendError((err as Error).message)
    } finally {
      setSending(false)
    }
  }

  const onKeyDown = (e: KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault()
      void send()
    }
  }

  return (
    <section className="thread chat" aria-label={`Messages with ${otherName}`}>
      <div className="thread-head">
        <h2 className="t-small font-semibold">Messages with {otherName}</h2>
        <p className="t-small text-stone">Phone numbers and addresses stay private. Everything stays in Pawfect.</p>
      </div>
      <div ref={body} className="thread-body" aria-live="polite">
        {error && <p className="error-text">Messages didn’t load. {error.message}</p>}
        {!messages && !error && <Loader variant="inline" label="Loading messages" />}
        {messages?.map((m) => <MessageItem key={m.id} message={m} own={m.fromUserId === actor.userId} />)}
      </div>
      {canSend ? (
        <form className="composer" onSubmit={send}>
          <label className="sr-only" htmlFor={`compose-${booking.id}`}>
            Message to {otherName}
          </label>
          <textarea
            id={`compose-${booking.id}`}
            className="textarea"
            placeholder={locked ? waitingNote : `Write to ${otherName}`}
            value={draft}
            disabled={locked}
            onChange={(e) => setDraft(e.target.value)}
            onKeyDown={onKeyDown}
          />
          {locked && <p className="t-small text-stone">{waitingNote}</p>}
          {sendError && <p className="error-text">{sendError}</p>}
          <div className="composer-actions">
            {canSendPhoto && !locked ? (
              <button type="button" className="text-button link t-small" onClick={sendPhoto} disabled={sending}>
                Send photo update
              </button>
            ) : (
              <span className="t-micro text-stone">Enter to send, Shift and Enter for a new line</span>
            )}
            <Button variant="quiet" type="submit" disabled={locked || sending || !draft.trim()}>
              {sending ? 'Sending…' : 'Send message'}
            </Button>
          </div>
        </form>
      ) : (
        <p className="composer t-small text-stone">Messages are read-only now that this booking has ended.</p>
      )}
    </section>
  )
}
