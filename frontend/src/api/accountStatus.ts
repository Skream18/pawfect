import type { Actor } from './errors'
import type { AccountView } from './schema'
import { send } from './http/httpApi'

/** Share concurrent account reads across the shell, inbox and open notification thread. */
export function createAccountLoader(load: (actor: Actor) => Promise<AccountView>, now = Date.now) {
  const entries = new Map<string, {value?: AccountView; at: number; pending?: Promise<AccountView>}>()
  const loader = (actor: Actor): Promise<AccountView> => {
    const key = `${actor.role}:${actor.userId}`
    let entry = entries.get(key)
    if (!entry) { entry = {at: 0}; entries.set(key, entry) }
    if (entry.pending) return entry.pending
    if (entry.value && now() - entry.at < 1000) return Promise.resolve(entry.value)
    const current = entry
    const pending = load(actor).then(value => {
      current.value = value; current.at = now(); return value
    }).finally(() => { current.pending = undefined })
    current.pending = pending
    return pending
  }
  return Object.assign(loader, {invalidate(actor: Actor) { entries.delete(`${actor.role}:${actor.userId}`) }})
}
export const loadAccountStatus = createAccountLoader(actor => send<AccountView>('/api/account/status', actor))
