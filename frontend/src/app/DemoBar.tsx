import { useNavigate } from 'react-router-dom'
import { demoClock } from '../api/client'
import { demo } from '../api/mock/mockApi'
import { useApi } from '../api/useApi'
import { DAY } from '../api/mock/time'
import { useAuth } from '../auth/context'
import { PERSONAS } from '../auth/demoAccounts'
import { ROLE_HOME } from '../auth/homes'
import type { AuthUser } from '../auth/types'

// TEMPORARY: the demo's own controls. "Switch to" signs straight in as a seeded person, skipping the code.
export function DemoBar({ user }: { user: AuthUser }) {
  const { signInAsDemo } = useAuth()
  const navigate = useNavigate()
  const { data: ahead = 0 } = useApi(async () => demo.aheadByMs(), [])
  const persona = PERSONAS.find((p) => p.userId === user.userId)

  const switchTo = (userId: string) => {
    const next = PERSONAS.find((p) => p.userId === userId)
    if (!next) return
    signInAsDemo(next)
    navigate(ROLE_HOME[next.role])
  }

  const days = Math.round(ahead / DAY)

  return (
    <div className="demo-bar" role="region" aria-label="Demo controls">
      <div className="wrap demo-bar-inner">
        <span className="demo-tag">Demo</span>
        <p>
          Signed in as <strong>{user.name}</strong>
          <span className="hide-on-phone">, {persona?.note ?? 'your own account'}</span>.
        </p>
        <label className="demo-field">
          <span>Switch to</span>
          <select className="demo-select" value={persona ? user.userId : ''} onChange={(e) => switchTo(e.target.value)}>
            {!persona && <option value="">{user.name} (you)</option>}
            <optgroup label="Pet owners">
              {PERSONAS.filter((p) => p.role === 'OWNER').map((p) => (
                <option key={p.userId} value={p.userId}>
                  {p.name}
                </option>
              ))}
            </optgroup>
            <optgroup label="Sitters">
              {PERSONAS.filter((p) => p.role === 'SITTER').map((p) => (
                <option key={p.userId} value={p.userId}>
                  {p.name}
                </option>
              ))}
            </optgroup>
            <optgroup label="Pawfect staff">
              {PERSONAS.filter((p) => p.role === 'ADMIN').map((p) => (
                <option key={p.userId} value={p.userId}>
                  {p.name} (admin)
                </option>
              ))}
            </optgroup>
          </select>
        </label>
        <p className="demo-clock">
          Demo clock: {ahead === 0 ? 'now' : days >= 1 ? `${days} day${days === 1 ? '' : 's'} ahead` : `${Math.round(ahead / 3_600_000)} hours ahead`}
        </p>
        <button type="button" className="text-button link" onClick={() => demoClock.advance(DAY)}>
          Skip 24 hours
        </button>
        <button type="button" className="text-button link" onClick={() => demoClock.reset()}>
          Reset demo data
        </button>
      </div>
    </div>
  )
}
