import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, useParams } from 'react-router-dom'
import { ApiError } from '../../api/errors'
import { authApi } from '../../auth/client'
import { useAuth } from '../../auth/context'
import { MIN_PASSWORD, type CodeSent, type SignUpRole } from '../../auth/types'
import { Button } from '../../components/Button'
import { Field } from '../../components/Field'
import { CodeStep } from './CodeStep'
import { passwordStrength } from './helpers'
import { OrRule, PasswordField, SocialButtons } from './parts'

const ROLES: Record<string, { role: SignUpRole; label: string; title: string; sub: string }> = {
  owner: {
    role: 'OWNER',
    label: 'Pet owner',
    title: 'Create your account',
    sub: 'Book verified sitters and follow every stay in the app.',
  },
  sitter: {
    role: 'SITTER',
    label: 'Pet sitter',
    title: 'Become a Pawfect sitter',
    sub: 'Create your account, then send your documents for verification.',
  },
}

type Step = { name: 'email' } | { name: 'code'; sent: CodeSent } | { name: 'details'; email: string; ticket: string }

/**
 * Sign-up: email first, then the emailed code, then name and password. Verifying before the password means a
 * mistyped email is caught early and no unverified account is ever created.
 */
export default function RegisterPage() {
  const { role: slug = '' } = useParams()
  const { search } = useLocation()
  const { signedIn } = useAuth()
  const config = ROLES[slug]
  const [step, setStep] = useState<Step>({ name: 'email' })
  const [email, setEmail] = useState('')
  const [name, setName] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<{ field: 'email' | 'name' | 'password' | 'form'; message: string; code?: string }>()

  if (!config) return <Navigate to={`/register${search}`} replace />
  const stepNumber = step.name === 'email' ? 1 : step.name === 'code' ? 2 : 3

  const sendCode = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError(undefined)
    try {
      setStep({ name: 'code', sent: await authApi.startRegistration(email, config.role) })
    } catch (err) {
      setError({ field: 'email', message: (err as Error).message, code: err instanceof ApiError ? err.code : undefined })
    } finally {
      setBusy(false)
    }
  }

  const create = async (e: FormEvent) => {
    e.preventDefault()
    if (step.name !== 'details') return
    if (!name.trim()) return setError({ field: 'name', message: 'Enter your name.' })
    if (password.length < MIN_PASSWORD) {
      return setError({ field: 'password', message: `Use at least ${MIN_PASSWORD} characters.` })
    }
    setBusy(true)
    setError(undefined)
    try {
      // AuthLayout sends the new account on to its area once it's signed in.
      signedIn(await authApi.completeRegistration({ ticket: step.ticket, name, password }))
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
          {config.label} · Step <span className="num">{stepNumber}</span> of 3
        </span>
        {step.name === 'email' && (
          <Link to={`/register${search}`} className="link">
            Change
          </Link>
        )}
      </p>

      {step.name === 'email' && (
        <form className="auth-form" onSubmit={sendCode} noValidate>
          <div className="auth-head">
            <h1 className="auth-title">{config.title}</h1>
            <p className="auth-sub">{config.sub}</p>
          </div>
          <SocialButtons verb="Sign up" />
          <OrRule />
          <Field
            label="Email"
            type="email"
            name="email"
            autoComplete="email"
            inputMode="email"
            autoFocus
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            hint="We’ll send a code to check it’s yours."
            error={error?.field === 'email' ? error.message : undefined}
          />
          {error?.code === 'EMAIL_TAKEN' && (
            <Link to={`/login${search}`} className="link-inline t-small">
              Log in instead
            </Link>
          )}
          <Button type="submit" disabled={busy || !email.trim()} className="auth-submit">
            {busy ? 'Sending code…' : 'Continue'}
          </Button>
          <p className="t-micro auth-muted">
            By signing up you agree to the{' '}
            <Link to="/terms" className="link-inline">
              Terms of Service
            </Link>{' '}
            and{' '}
            <Link to="/privacy" className="link-inline">
              Privacy Policy
            </Link>
            .
          </p>
          <p className="t-small auth-switch">
            Already have an account?{' '}
            <Link to={`/login${search}`} className="link-inline">
              Log in
            </Link>
          </p>
        </form>
      )}

      {step.name === 'code' && (
        <CodeStep
          sent={step.sent}
          onVerify={async (code) => {
            const { ticket } = await authApi.verifyRegistrationCode(step.sent.email, code)
            setStep({ name: 'details', email: step.sent.email, ticket })
          }}
          onResend={() => authApi.resendCode(step.sent.email, 'REGISTER')}
          onBack={() => setStep({ name: 'email' })}
          backLabel="Use a different email"
        />
      )}

      {step.name === 'details' && (
        <form className="auth-form" onSubmit={create} noValidate>
          <div className="auth-head">
            <h1 className="auth-title">Almost done</h1>
            <p className="auth-sub">
              <strong>{step.email}</strong> is confirmed. Add your name and choose a password.
            </p>
          </div>
          <Field
            label="Your name"
            name="name"
            autoComplete="name"
            autoFocus
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
            error={error?.field === 'name' ? error.message : undefined}
          />
          {/* Lets password managers save the email with the new password. */}
          <input type="email" name="email" autoComplete="username" value={step.email} readOnly hidden />
          <div>
            <PasswordField
              label="Password"
              name="new-password"
              autoComplete="new-password"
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
          {error?.field === 'form' && <p className="error-text">{error.message}</p>}
          <Button type="submit" disabled={busy} className="auth-submit">
            {busy ? 'Creating account…' : 'Create account'}
          </Button>
        </form>
      )}
    </div>
  )
}
