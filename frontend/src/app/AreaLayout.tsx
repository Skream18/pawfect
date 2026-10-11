import { useEffect } from 'react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { Loader } from '../components/Loader'
import type { Persona } from '../viewAs/personas'
import { personaFor, useViewAs } from '../viewAs/context'
import { DemoBar } from './DemoBar'

const NAV: Record<Persona['role'], { to: string; label: string; end?: boolean }[]> = {
  OWNER: [
    { to: '/owner/search', label: 'Find a sitter' },
    { to: '/owner', label: 'My bookings', end: true },
  ],
  SITTER: [{ to: '/sitter', label: 'Requests', end: true }],
}

/** The signed-in shell for one role. Entering /owner or /sitter picks a persona for that role (viewAsRole). */
export function AreaLayout({ role }: { role: Persona['role'] }) {
  const { viewAsRole, setViewAsRole } = useViewAs()
  const persona = personaFor(role, viewAsRole)

  useEffect(() => {
    if (viewAsRole !== persona) setViewAsRole(persona)
  }, [viewAsRole, persona, setViewAsRole])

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
        <nav aria-label="Main" className="site-nav t-small">
          {NAV[role].map((item) => (
            <NavLink key={item.to} to={item.to} end={item.end} className="link link-nav">
              {item.label}
            </NavLink>
          ))}
        </nav>
      </header>
      <main id="main" className="wrap app-main">
        {viewAsRole === persona ? <Outlet context={persona} /> : <Loader />}
      </main>
    </>
  )
}
