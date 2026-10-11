import type { ReactNode } from 'react'
import { Navigate } from 'react-router-dom'
import { api } from '../../api/client'
import { useApi } from '../../api/useApi'
import { useActor } from '../../app/useActor'
import { Loader } from '../../components/Loader'

/** Approved sitters get their screens; everyone else is sent to the application. */
export function ApprovedOnly({ children }: { children: ReactNode }) {
  const actor = useActor()
  const { data, error } = useApi(() => api.getMyApplication(actor), [actor.userId])
  if (error) return <p className="error-text">{error.message}</p>
  if (data === undefined) return <Loader />
  if (!data?.approved) return <Navigate to="/sitter/application" replace />
  return <>{children}</>
}
