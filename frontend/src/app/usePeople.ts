import { useMemo } from 'react'
import { api } from '../api/client'
import { useApi } from '../api/useApi'

/** Display names for user ids. */
export function usePeople() {
  const { data } = useApi(() => api.listPeople(), [])
  return useMemo(() => {
    const full = (id: string) => data?.find((p) => p.id === id)?.name ?? id
    return { full, first: (id: string) => full(id).split(' ')[0] }
  }, [data])
}
