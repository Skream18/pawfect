import type { Money } from '../api/types'

const ZONE = 'Asia/Hong_Kong'

export function money(m: Money) {
  return `HK$ ${(m.amountMinor / 100).toLocaleString('en-HK', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

export function wholeMoney(m: Money) {
  return `HK$ ${Math.round(m.amountMinor / 100).toLocaleString('en-HK')}`
}

const day = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' })
const dayWithWeekday = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric', month: 'short', timeZone: 'UTC' })
const dateTime = new Intl.DateTimeFormat('en-GB', {
  weekday: 'short',
  day: 'numeric',
  month: 'short',
  hour: 'numeric',
  minute: '2-digit',
  hour12: true,
  timeZone: ZONE,
})
const zonedDay = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', timeZone: ZONE })
const zonedWeekday = new Intl.DateTimeFormat('en-GB', { weekday: 'long', day: 'numeric', month: 'long', timeZone: ZONE })
const time = new Intl.DateTimeFormat('en-GB', { hour: 'numeric', minute: '2-digit', hour12: true, timeZone: ZONE })

/** A yyyy-mm-dd stay date, e.g. "14 Nov". */
export const shortDate = (date: string) => day.format(new Date(`${date}T00:00:00Z`))
export const longDate = (date: string) => dayWithWeekday.format(new Date(`${date}T00:00:00Z`))

/** "14 to 17 Nov" for a stay. */
export function stayDates(start: string, end: string) {
  const s = new Date(`${start}T00:00:00Z`)
  const e = new Date(`${end}T00:00:00Z`)
  if (s.getUTCMonth() === e.getUTCMonth()) return `${s.getUTCDate()} to ${shortDate(end)}`
  return `${shortDate(start)} to ${shortDate(end)}`
}

export const moment = (iso: string) => dateTime.format(new Date(iso))
export const clockTime = (iso: string) => time.format(new Date(iso))

const hkDay = (ms: number) => new Date(ms + 8 * 3_600_000).toISOString().slice(0, 10)

/** For an inbox row: the time if it was today in Hong Kong, otherwise the day, e.g. "9 Oct". */
export const inboxTime = (iso: string, now: number) =>
  hkDay(Date.parse(iso)) === hkDay(now) ? time.format(new Date(iso)) : zonedDay.format(new Date(iso))

/** A divider between days in a conversation: "Today", "Yesterday" or "Thursday 9 October". */
export function dayHeading(iso: string, now: number) {
  const day = hkDay(Date.parse(iso))
  if (day === hkDay(now)) return 'Today'
  if (day === hkDay(now - 86_400_000)) return 'Yesterday'
  return zonedWeekday.format(new Date(iso)).replace(',', '')
}

/** "in 21 hours", "in 3 days", "2 hours ago". */
export function relative(iso: string, now: number) {
  const diff = Date.parse(iso) - now
  const abs = Math.abs(diff)
  const hours = Math.round(abs / 3_600_000)
  const amount = hours < 1 ? `${Math.max(1, Math.round(abs / 60_000))} minutes` : hours < 48 ? `${hours} hour${hours === 1 ? '' : 's'}` : `${Math.round(hours / 24)} days`
  return diff >= 0 ? `in ${amount}` : `${amount} ago`
}

export const nightsLabel = (n: number) => `${n} night${n === 1 ? '' : 's'}`
