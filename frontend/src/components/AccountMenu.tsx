import { useEffect, useId, useRef, useState, type FocusEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/context'
import { ROLE_HOME, ROLE_LABEL } from '../auth/homes'
import { UserIcon } from './icons'

/** The top-right "Log in" link and profile button, with a small menu for signing up, in, or out. */
export function AccountMenu() {
  const { user, seenBefore, signOut } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const root = useRef<HTMLDivElement>(null)
  const button = useRef<HTMLButtonElement>(null)
  const panel = useRef<HTMLDivElement>(null)
  const panelId = useId()

  useEffect(() => {
    if (!open) return
    panel.current?.querySelector<HTMLElement>('a, button')?.focus()
    const onPointer = (e: PointerEvent) => {
      if (!root.current?.contains(e.target as Node)) setOpen(false)
    }
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== 'Escape') return
      setOpen(false)
      button.current?.focus()
    }
    document.addEventListener('pointerdown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  const close = () => setOpen(false)
  const leaveOnBlur = (e: FocusEvent) => {
    if (!root.current?.contains(e.relatedTarget as Node)) setOpen(false)
  }

  const out = async () => {
    close()
    await signOut()
    navigate('/')
  }

  return (
    <div ref={root} className="account" onBlur={leaveOnBlur}>
      {user === null && (
        <Link to="/login" className="link link-nav t-small hide-on-phone">
          Log in
        </Link>
      )}
      <button
        ref={button}
        type="button"
        className="account-button"
        aria-expanded={open}
        aria-controls={panelId}
        aria-label={user ? `Account: ${user.name}` : 'Account'}
        onClick={() => setOpen((o) => !o)}
      >
        {user ? <span aria-hidden="true">{user.name.charAt(0).toUpperCase()}</span> : <UserIcon size={20} />}
      </button>

      <div ref={panel} id={panelId} className="account-panel" tabIndex={-1} hidden={!open}>
        {user ? (
          <>
            <div className="account-who">
              <p className="account-name">{user.name}</p>
              <p className="t-small account-email">{user.email}</p>
              <p className="t-micro account-role">{ROLE_LABEL[user.role]}</p>
            </div>
            <Link to={ROLE_HOME[user.role]} className="link t-small" onClick={close}>
              Your dashboard
            </Link>
            <button type="button" className="btn btn-quiet account-cta" onClick={out}>
              Sign out
            </button>
          </>
        ) : seenBefore ? (
          <>
            <p className="account-title">Welcome back</p>
            <p className="t-small account-copy">Log in to see your bookings and messages.</p>
            <Link to="/login" className="btn btn-primary account-cta" onClick={close}>
              Log in
            </Link>
            <p className="t-small">
              New here?{' '}
              <Link to="/register" className="link-inline" onClick={close}>
                Create an account
              </Link>
            </p>
          </>
        ) : (
          <>
            <p className="account-title">New to Pawfect?</p>
            <p className="t-small account-copy">Register first to book a sitter or apply to sit.</p>
            <Link to="/register" className="btn btn-primary account-cta" onClick={close}>
              Create an account
            </Link>
            <p className="t-small">
              Already registered?{' '}
              <Link to="/login" className="link-inline" onClick={close}>
                Log in
              </Link>
            </p>
          </>
        )}
      </div>
    </div>
  )
}
