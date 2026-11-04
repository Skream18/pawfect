import type { Message } from '../provisional'
import type { TransactionView } from '../types'
import { type BookingRecord, applyTimeouts, hkd, quote } from './rules'
import { DB_VERSION, type Db, seed } from './seed'
import { iso } from './time'

const KEY = 'pawfect.demo'

function load(): Db {
  try {
    const raw = localStorage.getItem(KEY)
    if (raw) {
      const parsed = JSON.parse(raw) as Db
      if (parsed.version === DB_VERSION) return parsed
    }
  } catch {
    // Storage blocked or corrupt: start from the seed.
  }
  return seed(Date.now())
}

let db: Db = load()
const listeners = new Set<() => void>()

export const getDb = () => db
export const now = () => Date.now() + db.clockOffsetMs

export function save(options: { requirePersistence?: boolean } = {}) {
  try {
    localStorage.setItem(KEY, JSON.stringify(db))
  } catch {
    if (options.requirePersistence) throw new Error('Browser storage is full or unavailable. Your report was not submitted. Try fewer or smaller attachments.');
    // Persisting is a convenience; the demo still works in memory.
  }
  listeners.forEach((listener) => listener())
}

export function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

// Another tab changed the demo data (say Mei in one window and Wing in another): pick it up, so messages
// sent there appear here without a refresh.
window.addEventListener('storage', (e) => {
  if (e.key !== KEY) return
  db = load()
  listeners.forEach((listener) => listener())
})

export function reset() {
  db = seed(Date.now())
  save()
}

/** Calls stay asynchronous like real ones, without a simulated network delay. */
export const latency = () => Promise.resolve()

let messageSeq = 0
export function systemMessage(bookingId: string, text: string, at = now()): Message {
  const message: Message = { id: `msg-live-${Date.now().toString(36)}-${++messageSeq}`, bookingId, kind: 'SYSTEM', text, sentAt: iso(at) }
  db.messages.push(message)
  return message
}

let txnSeq = 0
export function newTransaction(
  b: BookingRecord,
  kind: TransactionView['kind'],
  amountMinor: number,
  status: TransactionView['status'],
  extra: Partial<TransactionView> = {},
): TransactionView {
  const at = iso(now())
  const t: TransactionView = {
    id: `tx-live-${Date.now().toString(36)}-${++txnSeq}`,
    bookingId: b.id,
    kind,
    amount: hkd(amountMinor),
    status,
    createdAt: at,
    updatedAt: at,
    ...extra,
  }
  b.transactions.push(t)
  return t
}

export const firstName = (personId: string) => db.people.find((p) => p.id === personId)?.name.split(' ')[0] ?? personId

export function addPayout(b: BookingRecord) {
  newTransaction(b, 'SITTER_PAYOUT', quote(b.nightlyRateMinor, b.startDate, b.endDate).subtotal.amountMinor, 'PENDING')
}

/** What the scheduled job would have done by now. Returns true if anything changed. */
export function runTimeouts(): boolean {
  let changed = false
  for (const b of db.bookings) {
    const result = applyTimeouts(b, now())
    if (!result) continue
    changed = true
    if (result === 'EXPIRED') {
      systemMessage(b.id, `This request expired because ${firstName(b.sitterId)} didn’t reply within 24 hours.`, b.replyDeadline)
    } else if (result === 'PAYMENT_NOT_COMPLETED') {
      systemMessage(b.id, `Cancelled because it wasn’t paid by the deadline. ${firstName(b.sitterId)}’s dates were released.`, b.paymentDeadline)
    } else {
      addPayout(b)
      systemMessage(b.id, 'The stay ended and was marked complete.')
    }
  }
  return changed
}

/** Moves the demo clock forward. Money in flight settles, then deadlines are applied. */
export function advanceClock(ms: number) {
  if (ms <= 0) return
  db.clockOffsetMs += ms
  const at = iso(now())
  for (const b of db.bookings) {
    for (const t of b.transactions) {
      if (t.status === 'PENDING' || t.status === 'PROCESSING') {
        t.status = 'SUCCEEDED'
        t.updatedAt = at
      }
    }
  }
  runTimeouts()
  save()
}
