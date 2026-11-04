import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { ApiError } from '../../api/errors'
import { authApi } from '../../auth/client'
import { useAuth } from '../../auth/context'
import { Button } from '../../components/Button'
import { Field } from '../../components/Field'
import { OrRule, PasswordField, SocialButtons } from './parts'

/** Log in: email and password. A forgotten password is reset with an emailed code (ForgotPasswordPage). */
export default function LoginPage() {
  const { search } = useLocation()
  const { signedIn } = useAuth()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<{ message: string; code?: string }>()

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (!email.trim() || !password) return setError({ message: 'Enter your email and password.' })
    setBusy(true)
    setError(undefined)
    try {
      // AuthLayout sends them on to ?next= or their area once signed in.
      signedIn(await authApi.login(email, password))
    } catch (err) {
      setError({ message: (err as Error).message, code: err instanceof ApiError ? err.code : undefined })
      setBusy(false)
    }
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
        <div>
          <PasswordField
            label="Password"
            name="password"
            autoComplete="current-password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            error={error?.message}
          />
          <div className="auth-links t-small">
            <Link to={`/forgot-password${search}`} state={{ email }} className="link">
              Forgot password?
            </Link>
          </div>
        </div>
        {(error?.code === 'BAD_CREDENTIALS' || error?.code === 'ACCOUNT_LOCKED') && (
          <p className="t-small auth-muted">
            Can’t remember it?{' '}
            <Link to={`/forgot-password${search}`} state={{ email }} className="link-inline">
              Reset your password
            </Link>{' '}
            with a code sent to your email.
          </p>
        )}
        <Button type="submit" disabled={busy} className="auth-submit">
          {busy ? 'Logging in…' : 'Log in'}
        </Button>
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
