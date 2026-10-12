import { useOutletContext } from 'react-router-dom'
import type { AuthUser } from '../auth/types'

/** The signed-in person, for screens inside an area (from AreaLayout). */
export const useActor = () => useOutletContext<AuthUser>()
