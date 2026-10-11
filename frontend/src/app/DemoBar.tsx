import { useNavigate } from 'react-router-dom'
import { demo } from '../api/mock/mockApi'
import { useApi } from '../api/useApi'
import { DAY } from '../api/mock/time'
import { PERSONAS, ROLE_HOME, type Persona } from '../viewAs/personas'
import { useViewAs } from '../viewAs/context'

// TEMPORARY: the demo's own controls. Delete with the mock server and the viewAsRole stub.
export function DemoBar({ persona }: { persona: Persona }) {
  const { setViewAsRole } = useViewAs()
  const navigate = useNavigate()
  const { data: ahead = 0 } = useApi(async () => demo.aheadByMs(), [])

  const switchTo = (key: string) => {
    const next = PERSONAS.find((p) => `${p.role}:${p.userId}` === key)
    if (!next) return
    setViewAsRole(next)
    navigate(ROLE_HOME[next.role])
  }

  const days = Math.round(ahead / DAY)

  return (
    <div className="demo-bar" role="region" aria-label="Demo controls">
      <div className="wrap demo-bar-inner">
        <span className="demo-tag">Demo</span>
        <p>
          Viewing as <strong>{persona.name}</strong>
          <span className="hide-on-phone">, {persona.note}</span>.
        </p>
        <label className="demo-field">
          <span>Switch to</span>
          <select className="demo-select" value={`${persona.role}:${persona.userId}`} onChange={(e) => switchTo(e.target.value)}>
            <optgroup label="Pet owners">
              {PERSONAS.filter((p) => p.role === 'OWNER').map((p) => (
                <option key={p.userId} value={`OWNER:${p.userId}`}>
                  {p.name}
                </option>
              ))}
            </optgroup>
            <optgroup label="Sitters">
              {PERSONAS.filter((p) => p.role === 'SITTER').map((p) => (
                <option key={p.userId} value={`SITTER:${p.userId}`}>
                  {p.name}
                </option>
              ))}
            </optgroup>
            <optgroup label="Pawfect staff">
              {PERSONAS.filter((p) => p.role === 'ADMIN').map((p) => (
                <option key={p.userId} value={`ADMIN:${p.userId}`}>
                  {p.name} (admin)
                </option>
              ))}
            </optgroup>
          </select>
        </label>
        <p className="demo-clock">
          Demo clock: {ahead === 0 ? 'now' : days >= 1 ? `${days} day${days === 1 ? '' : 's'} ahead` : `${Math.round(ahead / 3_600_000)} hours ahead`}
        </p>
        <button type="button" className="text-button link" onClick={() => demo.advance(DAY)}>
          Skip 24 hours
        </button>
        <button type="button" className="text-button link" onClick={() => demo.reset()}>
          Reset demo data
        </button>
      </div>
    </div>
  )
}
