import { useOutletContext } from 'react-router-dom'
import type { Persona } from '../viewAs/personas'

/** The persona the current area is viewed as (from AreaLayout). Replaced by the signed-in user later. */
export const useActor = () => useOutletContext<Persona>()
