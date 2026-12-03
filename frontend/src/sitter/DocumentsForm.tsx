import { useState } from 'react'
import { Button } from '../components/Button'

const REQUIRED = [
  { key: 'id', label: 'Photo ID', spec: 'HKID card or passport, with all four corners and your photo visible.' },
  {
    key: 'address',
    label: 'Proof of address',
    spec: 'A utility bill or bank statement from the last three months, showing your name and address.',
  },
] as const

const ACCEPTED = ['application/pdf', 'image/jpeg', 'image/png']
// Vercel passes at most 4.5 MB of request body through to the backend, and two files are sent together.
const MAX_BYTES = 2 * 1024 * 1024

interface Props {
  /** "submit" needs both documents; "resubmit" needs at least one replacement. */
  mode: 'submit' | 'resubmit'
  onSubmit: (files: { governmentId?: File; proofOfAddress?: File }) => Promise<void>
}

/** Submit Verification Documents (§3.2.2). The files are stored by the backend for an admin to open. */
export function DocumentsForm({ mode, onSubmit }: Props) {
  const [files, setFiles] = useState<Record<string, File>>({})
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [sending, setSending] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const choose = (key: string, file: File | undefined) => {
    if (!file) return
    if (!ACCEPTED.includes(file.type)) {
      setErrors((e) => ({ ...e, [key]: 'Upload a PDF, JPG or PNG file.' }))
      return
    }
    if (file.size > MAX_BYTES) {
      setErrors((e) => ({ ...e, [key]: 'That file is over 2 MB. Upload a smaller scan or a lower-resolution photo.' }))
      return
    }
    setErrors((e) => ({ ...e, [key]: '' }))
    setFiles((f) => ({ ...f, [key]: file }))
  }

  const chosen = Object.values(files)
  const ready = mode === 'submit' ? REQUIRED.every((d) => files[d.key]) : chosen.length > 0

  const submit = async () => {
    setSending(true)
    setError(null)
    try {
      await onSubmit({ governmentId: files.id, proofOfAddress: files.address })
    } catch (err) {
      setError((err as Error).message)
      setSending(false)
    }
  }

  return (
    <div className="stack">
      <ul className="list panel">
        {REQUIRED.map((doc) => (
          <li key={doc.key} className="doc-slot">
            <div className="stack" style={{ gap: 'var(--s-1)' }}>
              <span className="font-semibold">{doc.label}</span>
              <span className="t-small text-stone">{doc.spec}</span>
              {files[doc.key] && <span className="t-small">Chosen: {files[doc.key].name}</span>}
              {errors[doc.key] && <span className="field-error">{errors[doc.key]}</span>}
            </div>
            <label className="btn btn-quiet doc-pick">
              {files[doc.key] ? 'Replace file' : 'Choose file'}
              <input
                type="file"
                accept=".pdf,.jpg,.jpeg,.png"
                className="sr-only-input"
                aria-label={`${doc.label}: choose a file`}
                onChange={(e) => choose(doc.key, e.target.files?.[0])}
              />
            </label>
          </li>
        ))}
      </ul>
      <p className="t-small text-stone">PDF, JPG or PNG, up to 2 MB each.</p>

      {ready && (
        <div className="note stack" style={{ gap: 'var(--s-2)' }}>
          <p className="t-body">You’re {mode === 'submit' ? 'submitting' : 'resubmitting'}:</p>
          <ul className="t-small" style={{ margin: 0, paddingLeft: '1.2em' }}>
            {chosen.map((file) => (
              <li key={file.name}>{file.name}</li>
            ))}
          </ul>
        </div>
      )}
      {error && <p className="error-text">{error}</p>}
      <div>
        <Button onClick={submit} disabled={!ready || sending}>
          {sending ? 'Submitting…' : mode === 'submit' ? 'Submit documents' : 'Resubmit documents'}
        </Button>
      </div>
    </div>
  )
}
