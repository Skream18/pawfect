import { useState, useSyncExternalStore } from 'react'
import { dismissDemoEmail, latestDemoEmail, subscribeInbox } from './inbox'

// TEMPORARY: shows the email the backend would have sent. Delete once real email exists.
export function DemoInbox() {
  const email = useSyncExternalStore(subscribeInbox, latestDemoEmail)
  const [copiedId, setCopiedId] = useState<number | null>(null)
  if (!email) return null

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(email.code)
      setCopiedId(email.id)
    } catch {
      // Clipboard blocked: the code is on screen to type.
    }
  }

  return (
    <aside key={email.id} className="demo-inbox" role="status" aria-label="Demo inbox">
      <div className="demo-inbox-head t-micro">
        <span className="demo-tag">Demo inbox</span>
        <button type="button" className="text-button demo-inbox-close" onClick={dismissDemoEmail} aria-label="Close demo inbox">
          ×
        </button>
      </div>
      <p className="t-micro demo-inbox-meta">
        To {email.to} · {email.subject}
      </p>
      <p className="t-small">
        Your Pawfect code is <strong className="demo-inbox-code num">{email.code}</strong>
      </p>
      <button type="button" className="text-button link demo-inbox-copy" onClick={copy}>
        {copiedId === email.id ? 'Copied' : 'Copy code'}
      </button>
      <p className="t-micro demo-inbox-note">No email is sent yet. This stands in for it.</p>
    </aside>
  )
}
