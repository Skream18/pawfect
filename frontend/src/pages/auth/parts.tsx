import { useEffect, useId, useRef, useState, type InputHTMLAttributes } from 'react'
import { EyeIcon, EyeOffIcon } from '../../components/icons'

const GoogleMark = () => (
  <svg width="18" height="18" viewBox="0 0 48 48" aria-hidden="true">
    <path fill="#FFC107" d="M43.6 20.1H42V20H24v8h11.3c-1.6 4.7-6.1 8-11.3 8-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 8 3l5.7-5.7C34 6.1 29.3 4 24 4 13 4 4 13 4 24s9 20 20 20 20-9 20-20c0-1.3-.1-2.6-.4-3.9z" />
    <path fill="#FF3D00" d="M6.3 14.7l6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 8 3l5.7-5.7C34 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z" />
    <path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2A11.9 11.9 0 0 1 24 36c-5.2 0-9.6-3.3-11.3-7.9l-6.5 5C9.5 39.6 16.2 44 24 44z" />
    <path fill="#1976D2" d="M43.6 20.1H42V20H24v8h11.3a12 12 0 0 1-4.1 5.6l6.2 5.2C37 39.2 44 34 44 24c0-1.3-.1-2.6-.4-3.9z" />
  </svg>
)

const AppleMark = () => (
  <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
    <path d="M12.15 6.9c-.95 0-2.42-1.08-3.96-1.04-2.04.03-3.91 1.18-4.96 3.01-2.12 3.68-.55 9.1 1.52 12.09 1.01 1.45 2.21 3.09 3.79 3.04 1.52-.07 2.09-.99 3.94-.99 1.83 0 2.35.99 3.96.95 1.64-.03 2.68-1.48 3.68-2.95 1.16-1.69 1.64-3.33 1.66-3.42-.04-.01-3.18-1.22-3.22-4.86-.03-3.04 2.48-4.49 2.6-4.56-1.43-2.09-3.62-2.32-4.39-2.38-2-.16-3.68 1.09-4.62 1.09zm3.38-3.07c.84-1.01 1.4-2.43 1.25-3.83-1.21.05-2.66.8-3.53 1.82-.78.9-1.45 2.34-1.27 3.71 1.34.1 2.72-.69 3.55-1.7" />
  </svg>
)

/**
 * Google and Apple sign-in, shown but not wired up yet: the backend adds these later.
 * aria-disabled (not disabled) keeps them focusable so the "coming soon" note can be read.
 */
export function SocialButtons({ verb }: { verb: 'Sign up' | 'Log in' }) {
  const noteId = useId()
  return (
    <div className="auth-social">
      {[
        { name: 'Google', mark: <GoogleMark /> },
        { name: 'Apple', mark: <AppleMark /> },
      ].map(({ name, mark }) => (
        <button
          key={name}
          type="button"
          className="auth-social-button"
          aria-disabled="true"
          aria-describedby={noteId}
          title="Coming soon"
          onClick={(e) => e.preventDefault()}
        >
          {mark}
          {verb} with {name}
        </button>
      ))}
      <p id={noteId} className="t-micro auth-soon">
        Google and Apple sign-in are coming soon.
      </p>
    </div>
  )
}

export const OrRule = () => (
  <div className="auth-or t-micro" role="separator">
    <span>or</span>
  </div>
)

type PasswordProps = InputHTMLAttributes<HTMLInputElement> & { label: string; hint?: string; error?: string }

/** A password field with a show/hide toggle. Same look as Field. */
export function PasswordField({ label, hint, error, ...input }: PasswordProps) {
  const id = useId()
  const [shown, setShown] = useState(false)
  const hintId = hint ? `${id}-hint` : undefined
  const errorId = error ? `${id}-error` : undefined
  return (
    <div className="field">
      <label htmlFor={id} className="field-label">
        {label}
      </label>
      {hint && (
        <p id={hintId} className="field-hint">
          {hint}
        </p>
      )}
      <div className="password-wrap">
        <input
          id={id}
          type={shown ? 'text' : 'password'}
          className="field-input"
          aria-invalid={error ? true : undefined}
          aria-describedby={[hintId, errorId].filter(Boolean).join(' ') || undefined}
          {...input}
        />
        <button
          type="button"
          className="password-toggle"
          aria-label={shown ? 'Hide password' : 'Show password'}
          aria-pressed={shown}
          onClick={() => setShown((s) => !s)}
        >
          {shown ? <EyeOffIcon size={18} /> : <EyeIcon size={18} />}
        </button>
      </div>
      {error && (
        <p id={errorId} className="field-error">
          {error}
        </p>
      )}
    </div>
  )
}

const LENGTH = 6

/**
 * Six boxes over one real input, so paste, autofill from the email (one-time-code) and screen readers all
 * work. Submits by itself once six digits are in.
 */
export function CodeInput({
  value,
  onChange,
  onComplete,
  error,
  disabled,
}: {
  value: string
  onChange: (code: string) => void
  onComplete: (code: string) => void
  error?: string
  disabled?: boolean
}) {
  const id = useId()
  const input = useRef<HTMLInputElement>(null)
  const [focused, setFocused] = useState(false)

  // On arrival, and back in the box after a wrong code.
  useEffect(() => {
    if (!disabled) input.current?.focus()
  }, [disabled])

  return (
    <div className="field code-field">
      <label htmlFor={id} className="field-label">
        6-digit code
      </label>
      <div className="code-boxes" data-focused={focused} data-invalid={!!error} onClick={() => input.current?.focus()}>
        <input
          ref={input}
          id={id}
          className="code-input"
          inputMode="numeric"
          autoComplete="one-time-code"
          pattern="[0-9]*"
          maxLength={LENGTH}
          value={value}
          disabled={disabled}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? `${id}-error` : undefined}
          onFocus={() => setFocused(true)}
          onBlur={() => setFocused(false)}
          onChange={(e) => {
            const next = e.target.value.replace(/\D/g, '').slice(0, LENGTH)
            onChange(next)
            if (next.length === LENGTH) onComplete(next)
          }}
        />
        {Array.from({ length: LENGTH }, (_, i) => (
          <span
            key={i}
            className="code-box num"
            aria-hidden="true"
            data-active={focused && (i === value.length || (i === LENGTH - 1 && value.length === LENGTH))}
          >
            {value[i] ?? ''}
          </span>
        ))}
      </div>
      {error && (
        <p id={`${id}-error`} className="field-error">
          {error}
        </p>
      )}
    </div>
  )
}
