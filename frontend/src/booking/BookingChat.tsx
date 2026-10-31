import { useEffect, useRef, useState, type ChangeEvent, type FormEvent, type KeyboardEvent } from 'react'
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

// Same limits as the backend (MessageService). The backend checks them again.
const MAX_FILES = 10
const MAX_FILE_KB = 20 * 1024

const sizeLabel = (kb: number) => (kb >= 1024 ? `${(kb / 1024).toFixed(1)} MB` : `${kb} KB`)
const lengthLabel = (seconds: number) => `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`

/** Reads a video's length in the browser. Falls back to 1 second if the browser can't read it. */
function videoSeconds(file: File): Promise<number> {
  return new Promise((resolve) => {
    const url = URL.createObjectURL(file)
    const video = document.createElement('video')
    const done = (seconds: number) => {
      URL.revokeObjectURL(url)
      resolve(seconds)
    }
    video.preload = 'metadata'
    video.onloadedmetadata = () => done(Number.isFinite(video.duration) ? Math.max(1, Math.round(video.duration)) : 1)
    video.onerror = () => done(1)
    video.src = url
  })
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

  // Photo and video messages from the backend: Pawfect keeps each file's name and size, not the file.
  if ((message.kind === 'PHOTO' || message.kind === 'VIDEO') && !message.media) {
    const label = message.kind === 'VIDEO' ? 'Video' : 'Photo'
    const files = message.attachments ?? []
    return (
      <div className={`chat-msg ${own ? 'chat-msg-own' : ''}`}>
        <div className={`bubble ${own ? 'bubble-own' : ''}`}>
          <p className="font-semibold">{files.length > 1 ? `${files.length} ${label.toLowerCase()}s sent` : `${label} sent`}</p>
          {files.map((a, i) => (
            <p key={`${a.fileUrl}-${i}`} className="t-small">
              {a.fileUrl} ({sizeLabel(a.fileSizeKb)}
              {message.kind === 'VIDEO' && message.durationSeconds ? `, ${lengthLabel(message.durationSeconds)}` : ''})
            </p>
          ))}
        </div>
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

/** Booking-scoped chat for both sides (§3.4). Contact details never appear; it stays locked until the booking is paid and is read-only once it ends. */
export function BookingChat({ booking, actor, otherName }: Props) {
  const { data: messages, error } = useApi(() => api.listMessages(actor, booking.id), [booking.id, actor.userId])
  const [draft, setDraft] = useState('')
  const [sending, setSending] = useState(false)
  const [sendError, setSendError] = useState<string | null>(null)
  const body = useRef<HTMLDivElement>(null)
  const photoInput = useRef<HTMLInputElement>(null)
  const videoInput = useRef<HTMLInputElement>(null)

  const canSend = booking.allowedActions.includes('SEND_MESSAGE')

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

  const sendFiles = async (fileType: 'PHOTO' | 'VIDEO', list: FileList | null) => {
    const files = Array.from(list ?? [])
    if (locked || files.length === 0) return
    if (files.length > MAX_FILES) {
      setSendError(`Send up to ${MAX_FILES} files at a time.`)
      return
    }
    const tooBig = files.find((f) => f.size / 1024 > MAX_FILE_KB)
    if (tooBig) {
      setSendError(`${tooBig.name} is over 20 MB.`)
      return
    }
    setSending(true)
    setSendError(null)
    try {
      const sent = await api.sendMedia(actor, booking.id, {
        fileType,
        files: files.map((f) => ({ fileUrl: f.name, fileSizeKb: Math.max(1, Math.ceil(f.size / 1024)) })),
        durationSeconds: fileType === 'VIDEO' ? await videoSeconds(files[0]) : undefined,
      })
      console.log('sendMedia response', sent)
    } catch (err) {
      console.log('sendMedia failed', err)
      setSendError((err as Error).message)
    } finally {
      setSending(false)
    }
  }

  const onPick = (fileType: 'PHOTO' | 'VIDEO') => (e: ChangeEvent<HTMLInputElement>) => {
    void sendFiles(fileType, e.target.files)
    e.target.value = '' // so choosing the same file again still fires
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
          <input ref={photoInput} type="file" accept="image/*" multiple hidden onChange={onPick('PHOTO')} />
          <input ref={videoInput} type="file" accept="video/*" hidden onChange={onPick('VIDEO')} />
          <div className="composer-actions">
            <span className="row-actions t-small">
              <button
                type="button"
                className="text-button link"
                onClick={() => photoInput.current?.click()}
                disabled={locked || sending}
              >
                Photo
              </button>
              <button
                type="button"
                className="text-button link"
                onClick={() => videoInput.current?.click()}
                disabled={locked || sending}
              >
                Video
              </button>
            </span>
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