import { useCallback, useEffect, useState, type DependencyList } from 'react'
import { api } from './client'

interface State<T> {
  data?: T
  error?: Error
  loading: boolean
}

/** Loads once, then refreshes quietly (keeping the old data on screen) whenever the API reports a change. */
export function useApi<T>(load: () => Promise<T>, deps: DependencyList) {
  const [state, setState] = useState<State<T>>({ loading: true })
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let live = true
    let inFlight = false
    const refresh = () => {
      if (inFlight) return
      inFlight = true
      setState((s) => ({ ...s, loading: true }))
      load().then(
        (data) => live && setState({ data, loading: false }),
        (error: Error) => live && setState((s) => ({ ...s, error, loading: false })),
      ).finally(() => { inFlight = false })
    }
    refresh()
    const unsubscribe = api.subscribe(refresh)
    return () => { live = false; unsubscribe() }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, version])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  return { ...state, reload }
}
