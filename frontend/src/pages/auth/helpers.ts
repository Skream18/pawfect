import { useEffect, useState } from 'react'

/** A rough guide only; the server's rule is just the minimum length. */
export function passwordStrength(password: string): { label: string; level: 0 | 1 | 2 | 3 } {
  if (!password) return { label: '', level: 0 }
  if (password.length < 8) return { label: 'Too short', level: 1 }
  const kinds = [/[a-z]/, /[A-Z]/, /\d/, /[^A-Za-z0-9]/].filter((r) => r.test(password)).length
  if (password.length >= 12 && kinds >= 3) return { label: 'Strong', level: 3 }
  return { label: kinds >= 2 ? 'Good' : 'Okay, but add a number or symbol', level: 2 }
}

/** Seconds left until `at`, ticking once a second. */
export function useCountdown(at: number) {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    if (Date.now() >= at) return
    const timer = window.setInterval(() => {
      setNow(Date.now())
      if (Date.now() >= at) window.clearInterval(timer)
    }, 1000)
    return () => window.clearInterval(timer)
  }, [at])
  return Math.max(0, Math.ceil((at - now) / 1000))
}
