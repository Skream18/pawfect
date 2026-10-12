import { useAuth } from '../../auth/context'
import { ROLE_HOME } from '../../auth/homes'

/**
 * Where the landing page's "Find a sitter" and "Become a sitter" go. Signed out, they start sign-up with the
 * role already picked; signed in, one email is one role, so only that person's own area is offered.
 */
export function useLandingLinks() {
  const { user } = useAuth()
  if (!user) {
    return { findSitter: '/register/owner?next=/owner/search', becomeSitter: '/register/sitter', dashboard: null }
  }
  return {
    findSitter: user.role === 'OWNER' ? '/owner/search' : null,
    becomeSitter: null,
    dashboard: user.role === 'OWNER' ? null : ROLE_HOME[user.role],
  }
}
