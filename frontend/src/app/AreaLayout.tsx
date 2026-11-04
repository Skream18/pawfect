import { Link, Navigate, NavLink, Outlet, useLocation } from 'react-router-dom'
import { api } from '../api/client'
import { moderation, moderationAvailable } from '../moderation/client'
import { useApi } from '../api/useApi'
import { useAuth } from '../auth/context'
import { ROLE_HOME } from '../auth/homes'
import type { AuthUser } from '../auth/types'
import { AccountMenu } from '../components/AccountMenu'
import { Loader } from '../components/Loader'
import { DemoBar } from './DemoBar'

interface NavItem {
  to: string
  label: string
  end?: boolean
  /** Unread messages, shown as a count. */
  count?: number
}

const OWNER_NAV: NavItem[] = [
  { to: '/owner/search', label: 'Find a sitter' },
  { to: '/owner', label: 'My bookings', end: true },
  { to: '/owner/messages', label: 'Messages' },
  { to: '/owner/reports', label: 'My reports' },
]
const SITTER_NAV: NavItem[] = [
  { to: '/sitter', label: 'Requests', end: true },
  { to: '/sitter/messages', label: 'Messages' },
  { to: '/sitter/calendar', label: 'Calendar' },
  { to: '/sitter/earnings', label: 'Earnings' },
  { to: '/sitter/profile', label: 'Profile' },
  { to: '/sitter/reports', label: 'My reports' },
]
const APPLICANT_NAV: NavItem[] = [
  { to: '/sitter/application', label: 'Application' },
  { to: '/sitter/profile', label: 'Profile' },
  { to: '/sitter/messages', label: 'Messages' },
  { to: '/sitter/reports', label: 'My reports' },
]
const ADMIN_NAV: NavItem[] = [{ to: '/admin', label: 'Verification queue', end: true }, { to: '/admin/reports', label: 'Reports' }, { to: '/admin/accounts', label: 'Accounts' }]

function useNav(persona: AuthUser): NavItem[] {
  const { data: application } = useApi(
    () => (persona.role === 'SITTER' ? api.getMyApplication(persona) : Promise.resolve(null)),
    [persona.userId],
  )
  const { data: conversations } = useApi(() => api.listConversations(persona), [persona.userId])
  const unread = conversations?.reduce((sum, c) => sum + c.unreadCount, 0) ?? 0
  const withCount = (items: NavItem[]) => items.map((item) => (item.label === 'Messages' ? { ...item, count: unread } : item))

  if (persona.role === 'OWNER') return withCount(OWNER_NAV)
  if (persona.role === 'ADMIN') return ADMIN_NAV
  return application?.approved ? withCount(SITTER_NAV) : withCount(APPLICANT_NAV)
}

/** The signed-in shell for one role. Signed-out visitors go to log in; anyone else goes to their own area. */
export function AreaLayout({ role }: { role: AuthUser['role'] }) {
  const { user } = useAuth()
  const { pathname, search } = useLocation()

  if (user === undefined) return <Loader />
  if (!user) return <Navigate to={`/login?next=${encodeURIComponent(pathname + search)}`} replace />
  if (user.role !== role) return <Navigate to={ROLE_HOME[user.role]} replace />
  return <AreaShell user={user} />
}

function AreaShell({ user }: { user: AuthUser }) {
  const { pathname } = useLocation()
  const nav = useNav(user)
  const { data: account, error: accountError, reload: reloadAccount } = useApi(() => moderationAvailable ? moderation.account(user) : Promise.resolve(null), [user.userId])

  return (
    <>
      <a href="#main" className="skip-link">
        Skip to content
      </a>
      <DemoBar user={user} />
      <header className="wrap site-header">
        <Link to="/" className="wordmark" aria-label="Pawfect home">
          Pawfect
        </Link>
        <div className="header-end">
          <nav aria-label="Main" className="site-nav app-nav t-small">
            {nav.map((item) => (
              <NavLink key={item.to} to={item.to} end={item.end} className="link link-nav">
                {item.label}
                {!!item.count && (
                  <span className="count-badge nav-count">
                    {item.count}
                    <span className="sr-only"> unread</span>
                  </span>
                )}
              </NavLink>
            ))}
          </nav>
          <AccountMenu />
        </div>
      </header>
      <main id="main" className="wrap app-main">

        {accountError ? <section className="panel panel-pad"><p className="error-text" role="alert">Could not load your account status. {accountError.message}</p><button type="button" className="text-button link" onClick={reloadAccount}>Try again</button></section> : moderationAvailable && account === undefined ? <Loader /> : account?.suspended && !pathname.includes('/messages') && !pathname.endsWith('/reports') ? <section className="panel panel-pad"><h1 className="t-h1">Account suspended</h1><p>Your account has been suspended after an investigation. Read the decision in Messages or My reports. Contact Pawfect support to appeal this decision.</p></section> : <Outlet key={user.userId} context={user} />}
      </main>
    </>
  )
}
