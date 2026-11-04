import { useState, useRef, useId, type FormEvent, type ChangeEvent } from 'react'
import { readEvidence, MAX_EVIDENCE_FILES } from './evidence'
import { EvidenceList } from './EvidenceList'
import type { EvidenceAttachment } from './types'
import type { Actor } from '../api/errors'
import { Button } from '../components/Button'
import { moderation, moderationAvailable } from './client'
import { reportReasons, type ReportReason } from './types'

export function ReportButton({ actor, reviewId, userId, iconOnly = false }: { actor: Actor; reviewId?: string; userId?: string; iconOnly?: boolean }) {
  const formId = useId()
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState<ReportReason | ''>('')
  const [details, setDetails] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [sent, setSent] = useState(false)
  const [evidence, setEvidence] = useState<EvidenceAttachment[]>([])
  const [reading, setReading] = useState(false)
  const evidenceRef = useRef<EvidenceAttachment[]>([])
  const readingRef = useRef(false)
  function removeEvidence(id: string) {
    evidenceRef.current = evidenceRef.current.filter(file => file.id !== id)
    setEvidence(evidenceRef.current)
  }
  async function attach(e: ChangeEvent<HTMLInputElement>) {
    const files = Array.from(e.target.files ?? [])
    e.target.value = ''
    if (!files.length || readingRef.current) return
    if (files.length + evidenceRef.current.length > MAX_EVIDENCE_FILES) { setError('Attach up to 3 evidence files.'); return }
    readingRef.current = true; setReading(true); setError('')
    try {
      const added = await readEvidence(files)
      evidenceRef.current = [...evidenceRef.current, ...added]
      setEvidence(evidenceRef.current)
    } catch (e) { setError((e as Error).message) }
    finally { readingRef.current = false; setReading(false) }
  }
  if (!moderationAvailable || actor.role === 'ADMIN') return null
  if (sent) return <p role="status" className="t-small">Report sent. You can follow the outcome in My reports.</p>
  async function submit(e: FormEvent) {
    e.preventDefault()
    if (busy || readingRef.current) return
    if (!reason || !details.trim()) { setError('Choose a reason and describe what happened.'); return }
    setBusy(true); setError('')
    try { await moderation.submit(actor, { reviewId, userId, reason, details, evidence }); setSent(true) }
    catch (e) { setError((e as Error).message) }
    finally { setBusy(false) }
  }
  return <div className="stack" style={{ gap: 'var(--s-2)' }}>
    {iconOnly ? <button type="button" className="review-report-flag" onClick={() => setOpen(!open)} aria-expanded={open} aria-controls={open ? formId : undefined} title={open ? 'Close report form' : 'Report review'}>
      <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M5 21V4m0 0c5-4 9 4 14 0v10c-5 4-9-4-14 0" /></svg>
      <span className="sr-only">{open ? 'Close report form' : 'Report review'}</span>
    </button> : <Button variant="brand" type="button" onClick={() => setOpen(!open)} aria-expanded={open} aria-controls={open ? formId : undefined}><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M5 21V4m0 0c5-4 9 4 14 0v10c-5 4-9-4-14 0" /></svg><span>{open ? 'Close report form' : reviewId ? 'Report review' : 'Report user'}</span></Button>}

    {open && <form id={formId} onSubmit={submit} className="panel panel-pad stack" aria-label="Submit report">
      <label className="field">Reason<select className="input" value={reason} required onChange={e => setReason(e.target.value as ReportReason)}><option value="">Choose a reason</option>{Object.entries(reportReasons).map(([key,label]) => <option key={key} value={key}>{label}</option>)}</select></label>
      <label className="field">What happened?<textarea className="textarea" value={details} required maxLength={3000} onChange={e => setDetails(e.target.value)} /></label>
      <label className="field">Evidence (optional)<input type="file" accept="image/png,image/jpeg,image/webp,application/pdf" multiple disabled={reading || busy || evidence.length >= MAX_EVIDENCE_FILES} onChange={attach} /><span className="t-small text-stone">Up to 3 PNG, JPEG, WebP, or PDF files, 512 KB each.</span></label>
      {reading && <p role="status">Reading attachments...</p>}
      <EvidenceList files={evidence} onRemove={busy ? undefined : removeEvidence} />
      <p className="t-small text-stone">Only Pawfect admins review these details. Evidence is stored privately on the server with your report.</p>
      {error && <p className="error-text" role="alert">{error}</p>}
      <Button type="submit" disabled={busy || reading}>{busy ? 'Sending...' : 'Send report'}</Button>
    </form>}
  </div>
}
