/** Today's date in Hong Kong as yyyy-mm-dd, for a given server time. */
export const hkToday = (now: number) => new Date(now + 8 * 3_600_000).toISOString().slice(0, 10)

export const plusDays = (date: string, days: number) =>
  new Date(Date.parse(`${date}T00:00:00Z`) + days * 86_400_000).toISOString().slice(0, 10)
