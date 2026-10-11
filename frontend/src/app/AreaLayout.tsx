import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { api } from '../api/client'
import { useApi } from '../api/useApi'
import { Loader } from '../components/Loader'
import { personaFor, useViewAs } from '../viewAs/context'
import type { Persona } from '../viewAs/personas'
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
]
const SITTER_NAV: NavItem[] = [
  { to: '/sitter', label: 'Requests', end: true },
  { to: '/sitter/messages', label: 'Messages' },
  { to: '/sitter/calendar', label: 'Calendar' },
  { to: '/sitter/earnings', label: 'Earnings' },
  { to: '/sitter/profile', label: 'Profile' },
]
const APPLICANT_NAV: NavItem[] = [
  { to: '/sitter/application', label: 'Application' },
  { to: '/sitter/profile', label: 'Profile' },
]
const ADMIN_NAV: NavItem[] = [{ to: '/admin', label: 'Verification queue', end: true }]

function useNav(persona: Persona): NavItem[] {
  const { data: application } = useApi(
    () => (persona.role === 'SITTER' ? api.getMyApplication(persona) : Promise.resolve(null)),
    [persona.userId],
  )
  const { data: conversations } = useApi(() => api.listConversations(persona), [persona.userId])
  const unread = conversations?.reduce((sum, c) => sum + c.unreadCount, 0) ?? 0
  const withCount = (items: NavItem[]) => items.map((item) => (item.label === 'Messages' ? { ...item, count: unread } : item))

  if (persona.role === 'OWNER') return withCount(OWNER_NAV)
  if (persona.role === 'ADMIN') return ADMIN_NAV
  return application?.approved ? withCount(SITTER_NAV) : APPLICANT_NAV
}

/** The signed-in shell for one role. Entering /owner or /sitter picks a persona for that role (viewAsRole). */
export function AreaLayout({ role }: { role: Persona['role'] }) {
  const { viewAsRole, setViewAsRole } = useViewAs()
  // Chosen once, when the area is entered. Correcting on every change would fight the demo bar's switch,
  // because the router applies the navigation after the new persona is already set.
  const [entered] = useState(() => personaFor(role, viewAsRole))
  const persona = viewAsRole?.role === role ? viewAsRole : entered
  const nav = useNav(persona)

  useEffect(() => {
    if (viewAsRole?.role !== role) setViewAsRole(entered)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  return (
    <>
      <a href="#main" className="skip-link">
        Skip to content
      </a>
      <DemoBar persona={persona} />
      <header className="wrap site-header">
        <Link to="/" className="wordmark" aria-label="Pawfect home">
          Pawfect
        </Link>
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
      </header>
      <main id="main" className="wrap app-main">
        {viewAsRole === persona ? <Outlet key={persona.userId} context={persona} /> : <Loader />}
      </main>
    </>
  )
}
