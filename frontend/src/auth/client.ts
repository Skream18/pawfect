import { httpAuth } from './httpAuth'
import { mockAuth } from './mockAuth'
import type { AuthApi } from './types'

/**
 * Sign-up and sign-in. The in-browser mock by default; set VITE_AUTH_BACKEND=true (in frontend/.env.local) to use
 * the real backend: email codes through SendGrid and signed JWTs. No screen changes either way.
 */
export const authApi: AuthApi = import.meta.env.VITE_AUTH_BACKEND === 'true' ? httpAuth : mockAuth
