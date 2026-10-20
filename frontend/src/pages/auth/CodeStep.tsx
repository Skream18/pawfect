import { useState, type FormEvent } from 'react'
import type { CodeSent } from '../../auth/types'
import { Button } from '../../components/Button'
import { useCountdown } from './helpers'
import { CodeInput } from './parts'

interface Props {
  sent: CodeSent
  /** Throws with a message when the code is wrong. */
  onVerify: (code: string) => Promise<void>
  onResend: () => Promise<CodeSent>
  onBack: () => void
  backLabel: string
}

/** "Check your email": the code boxes, a resend countdown and a way back. */
export function CodeStep({ sent, onVerify, onResend, onBack, backLabel }: Props) {
  const [code, setCode] = useState('')
  const [resendAt, setResendAt] = useState(sent.resendAt)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string>()
  const [notice, setNotice] = useState<string>()
  const wait = useCountdown(resendAt)

  const verify = async (value: string) => {
    if (busy) return
    if (value.length !== 6) {
      setError('Enter all 6 digits.')
      return
    }
    setBusy(true)
    setError(undefined)
    try {
      await onVerify(value)
    } catch (err) {
      setError((err as Error).message)
      setCode('')
      setBusy(false)
    }
  }

  const submit = (e: FormEvent) => {
    e.preventDefault()
    void verify(code)
  }

  const resend = async () => {
    setError(undefined)
    setNotice(undefined)
    try {
      const again = await onResend()
      setResendAt(again.resendAt)
      setCode('')
      setNotice('A new code is on its way. The old one no longer works.')
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <form className="auth-form" onSubmit={submit} noValidate>
      <div className="auth-head">
        <h1 className="auth-title">Check your email</h1>
        <p className="auth-sub">
          We sent a 6-digit code to <strong>{sent.email}</strong>. It works for 10 minutes.
        </p>
      </div>
      <CodeInput value={code} onChange={setCode} onComplete={(c) => void verify(c)} error={error} disabled={busy} />
      <Button type="submit" disabled={busy} className="auth-submit">
        {busy ? 'Checking…' : 'Verify'}
      </Button>
      <div className="auth-links t-small">
        {wait > 0 ? (
          <span className="auth-muted">
            Resend code in <span className="num">{wait}</span>s
          </span>
        ) : (
          <button type="button" className="text-button link" onClick={resend}>
            Resend code
          </button>
        )}
        <button type="button" className="text-button link" onClick={onBack}>
          {backLabel}
        </button>
      </div>
      {notice && (
        <p className="t-small auth-muted" role="status">
          {notice}
        </p>
      )}
    </form>
  )
}
