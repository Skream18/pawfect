import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, clock, type Actor } from '../api/client'
import { verificationActionLabel } from '../api/labels'
import { addDays, hkDate } from '../api/mock/time'
import type { ApplicationActionInput } from '../api/provisional'
import type { VerificationAction, VerificationApplicationView } from '../api/types'
import { useApi } from '../api/useApi'

const SAM: Actor = { role: 'ADMIN', userId: 'sam' }

// TEMPORARY: there's no admin area yet, so the demo lets a sitter act as Sam, an admin. Delete with the mock.
export function AdminDemoPanel({ application }: { application: VerificationApplicationView }) {
  const { data: theirs } = useApi(() => api.getApplication(SAM, application.id), [application.id])
  const [error, setError] = useState<string | null>(null)

  const act = async (action: VerificationAction, input: ApplicationActionInput = {}) => {
    setError(null)
    try {
      await api.applicationAction(SAM, application.id, action, input)
    } catch (err) {
      setError((err as Error).message)
    }
  }

  const today = hkDate(clock.now())
  const buttons: { key: string; label: string; run: () => void }[] = (theirs?.allowedActions ?? []).flatMap((action) => {
    switch (action) {
      case 'START_BACKGROUND_CHECK':
        return [{ key: action, label: 'start a background check', run: () => act(action, { method: 'MANUAL' }) }]
      case 'RECORD_BACKGROUND_CHECK_RESULT':
        return [
          { key: 'pass', label: 'background check passed', run: () => act(action, { passed: true }) },
          { key: 'fail', label: 'background check failed', run: () => act(action, { passed: false }) },
        ]
      case 'REQUEST_REVISION':
        return [
          {
            key: action,
            label: 'request a revision',
            run: () =>
              act(action, {
                note: 'The proof of address is cut off at the bottom. Please upload the full page.',
                deadline: addDays(today, 7),
              }),
          },
        ]
      case 'REJECT':
        return [
          {
            key: action,
            label: 'reject',
            run: () => act(action, { reason: 'The ID document has expired. Apply again with a valid one.', reapplyAfter: addDays(today, 90) }),
          },
        ]
      default:
        return [{ key: action, label: verificationActionLabel[action].toLowerCase(), run: () => act(action) }]
    }
  })

  return (
    <aside className="demo-panel" aria-label="Demo controls for this application">
      <p className="t-small">
        <span className="demo-tag">Demo</span> Act as Sam, a Pawfect admin, to move this application along, or{' '}
        <Link to={`/admin/applications/${application.id}`} className="link-inline">
          review it in the admin area
        </Link>
        .
      </p>
      {buttons.length > 0 ? (
        <div className="demo-panel-actions t-small">
          {buttons.map((b) => (
            <button key={b.key} type="button" className="text-button link" onClick={b.run}>
              Sam: {b.label}
            </button>
          ))}
        </div>
      ) : (
        <p className="t-small text-stone">Sam has nothing to do on this application right now.</p>
      )}
      {error && <p className="error-text">{error}</p>}
    </aside>
  )
}
