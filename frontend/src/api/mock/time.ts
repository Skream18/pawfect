export const HOUR = 3_600_000
export const DAY = 24 * HOUR
const HK_OFFSET = 8 * HOUR

/** Midnight in Hong Kong at the start of a yyyy-mm-dd date. */
export function hkMidnight(date: string): number {
  return Date.parse(`${date}T00:00:00+08:00`)
}

export function hkDate(ms: number): string {
  return new Date(ms + HK_OFFSET).toISOString().slice(0, 10)
}

export function addDays(date: string, days: number): string {
  return new Date(Date.parse(`${date}T00:00:00Z`) + days * DAY).toISOString().slice(0, 10)
}

export function daysBetween(start: string, end: string): number {
  return Math.round((Date.parse(`${end}T00:00:00Z`) - Date.parse(`${start}T00:00:00Z`)) / DAY)
}

export const iso = (ms: number) => new Date(ms).toISOString()
