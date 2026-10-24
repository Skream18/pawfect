import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { authApi } from '../../auth/client'
import { useAuth } from '../../auth/context'
import { MIN_PASSWORD, type CodeSent } from '../../auth/types'
import { Button } from '../../components/Button'
import { Field } from '../../components/Field'
import { CodeStep } from './CodeStep'
import { passwordStrength } from './helpers'
import { PasswordField } from './parts'

type Step = { name: 'email' } | { name: 'code'; sent: CodeSent } | { name: 'password'; email: string; ticket: string }

/**
 * "Forgot password?": the same three steps as sign-up. Email first, then the emailed code, then a new password,
 * after which the person is signed in.
 */
export default function ForgotPasswordPage() {
  const { search, state } = useLocation()
  const { signedIn } = useAuth()
  const [step, setStep] = useState<Step>({ name: 'email' })
  const [email, setEmail] = useState(() => (state as { email?: string } | null)?.email ?? '')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<{ field: 'email' | 'password' | 'confirm' | 'form'; message: string }>()

  const stepNumber = step.name === 'email' ? 1 : step.name === 'code' ? 2 : 3

  const sendCode = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError(undefined)
    try {
      setStep({ name: 'code', sent: await authApi.startPasswordReset(email) })
    } catch (err) {
      setError({ field: 'email', message: (err as Error).message })
    } finally {
      setBusy(false)
    }
  }

  const save = async (e: FormEvent) => {
    e.preventDefault()
    if (step.name !== 'password') return
    if (password.length < MIN_PASSWORD) {
      return setError({ field: 'password', message: `Use at least ${MIN_PASSWORD} characters.` })
    }
    if (password !== confirm) return setError({ field: 'confirm', message: 'The two passwords don’t match.' })
    setBusy(true)
    setError(undefined)
    try {
      // AuthLayout sends them on to ?next= or their area once signed in.
      signedIn(await authApi.completePasswordReset({ ticket: step.ticket, password }))
    } catch (err) {
      setError({ field: 'form', message: (err as Error).message })
      setBusy(false)
    }
  }

  const strength = passwordStrength(password)

  return (
    <div className="auth-form-wrap">
      <p className="auth-step t-small">
        <span>
          Reset password · Step <span className="num">{stepNumber}</span> of 3
        </span>
      </p>

      {step.name === 'email' && (
        <form className="auth-form" onSubmit={sendCode} noValidate>
          <div className="auth-head">
            <h1 className="auth-title">Forgot your password?</h1>
            <p className="auth-sub">Enter the email you signed up with. We’ll send a code so you can choose a new password.</p>
          </div>
          <Field
            label="Email"
            type="email"
            name="email"
            autoComplete="username"
            inputMode="email"
            autoFocus
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            error={error?.field === 'email' ? error.message : undefined}
          />
          <Button type="submit" disabled={busy || !email.trim()} className="auth-submit">
            {busy ? 'Sending code…' : 'Send code'}
          </Button>
          <p className="t-small auth-switch">
            Remembered it?{' '}
            <Link to={`/login${search}`} className="link-inline">
              Back to log in
            </Link>
          </p>
        </form>
      )}

      {step.name === 'code' && (
        <CodeStep
          sent={step.sent}
          onVerify={async (code) => {
            const { ticket } = await authApi.verifyPasswordResetCode(step.sent.email, code)
            setStep({ name: 'password', email: step.sent.email, ticket })
          }}
          onResend={() => authApi.resendCode(step.sent.email, 'RESET_PASSWORD')}
          onBack={() => setStep({ name: 'email' })}
          backLabel="Use a different email"
        />
      )}

      {step.name === 'password' && (
        <form className="auth-form" onSubmit={save} noValidate>
          <div className="auth-head">
            <h1 className="auth-title">Choose a new password</h1>
            <p className="auth-sub">
              <strong>{step.email}</strong> is confirmed. Pick a new password to log in with from now on.
            </p>
          </div>
          {/* Lets password managers save the email with the new password. */}
          <input type="email" name="email" autoComplete="username" value={step.email} readOnly hidden />
          <div>
            <PasswordField
              label="New password"
              name="new-password"
              autoComplete="new-password"
              autoFocus
              required
              minLength={MIN_PASSWORD}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              hint={`At least ${MIN_PASSWORD} characters.`}
              error={error?.field === 'password' ? error.message : undefined}
            />
            {strength.level > 0 && (
              <div className="strength t-micro" data-level={strength.level}>
                <span className="strength-bar" aria-hidden="true">
                  <span />
                  <span />
                  <span />
                </span>
                <span>{strength.label}</span>
              </div>
            )}
          </div>
          <PasswordField
            label="Confirm new password"
            name="confirm-password"
            autoComplete="new-password"
            required
            value={confirm}
            onChange={(e) => setConfirm(e.target.value)}
            error={error?.field === 'confirm' ? error.message : undefined}
          />
          {error?.field === 'form' && <p className="error-text">{error.message}</p>}
          <Button type="submit" disabled={busy} className="auth-submit">
            {busy ? 'Saving…' : 'Save password and log in'}
          </Button>
        </form>
      )}
    </div>
  )
}
