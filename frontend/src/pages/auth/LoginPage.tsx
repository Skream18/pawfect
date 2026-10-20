import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { authApi } from '../../auth/client'
import { useAuth } from '../../auth/context'
import type { CodeSent } from '../../auth/types'
import { Button } from '../../components/Button'
import { Field } from '../../components/Field'
import { CodeStep } from './CodeStep'
import { OrRule, PasswordField, SocialButtons } from './parts'

/** Log in: email and password, then a code sent to that email. */
export default function LoginPage() {
  const { search } = useLocation()
  const { signedIn } = useAuth()
  const [sent, setSent] = useState<CodeSent | null>(null)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string>()

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (!email.trim() || !password) return setError('Enter your email and password.')
    setBusy(true)
    setError(undefined)
    try {
      setSent(await authApi.startLogin(email, password))
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  if (sent) {
    return (
      <div className="auth-form-wrap">
        <CodeStep
          sent={sent}
          // AuthLayout sends them on to ?next= or their area once signed in.
          onVerify={async (code) => signedIn(await authApi.verifyLoginCode(sent.email, code))}
          onResend={() => authApi.resendCode(sent.email, 'LOGIN')}
          onBack={() => {
            setSent(null)
            setPassword('')
          }}
          backLabel="Back to log in"
        />
      </div>
    )
  }

  return (
    <div className="auth-form-wrap">
      <form className="auth-form" onSubmit={submit} noValidate>
        <div className="auth-head">
          <h1 className="auth-title">Welcome back</h1>
          <p className="auth-sub">Log in to see your bookings, stays and messages.</p>
        </div>
        <SocialButtons verb="Log in" />
        <OrRule />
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
        />
        <PasswordField
          label="Password"
          name="password"
          autoComplete="current-password"
          required
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={error}
        />
        <Button type="submit" disabled={busy} className="auth-submit">
          {busy ? 'Checking…' : 'Log in'}
        </Button>
        <p className="t-small auth-muted">We’ll email you a code to finish logging in.</p>
        <p className="t-small auth-switch">
          New to Pawfect?{' '}
          <Link to={`/register${search}`} className="link-inline">
            Create an account
          </Link>
        </p>
      </form>
    </div>
  )
}
