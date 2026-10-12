import { mockAuth } from './mockAuth'
import type { AuthApi } from './types'

/** Sign-up and sign-in. The mock implements it today; the backend's HTTP client replaces it here. */
export const authApi: AuthApi = mockAuth
