// TEMPORARY: stands in for real email until the backend sends it. Delete with mockAuth and DemoInbox.

export interface DemoEmail {
  id: number
  to: string
  subject: string
  code: string
}

let seq = 0
let latest: DemoEmail | null = null
const listeners = new Set<() => void>()

export function sendDemoEmail(email: Omit<DemoEmail, 'id'>) {
  latest = { ...email, id: ++seq }
  listeners.forEach((listener) => listener())
}

export const latestDemoEmail = () => latest

export function dismissDemoEmail() {
  latest = null
  listeners.forEach((listener) => listener())
}

export function subscribeInbox(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}
