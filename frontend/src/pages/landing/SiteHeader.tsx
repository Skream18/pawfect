import { Link } from 'react-router-dom'
import { AccountMenu } from '../../components/AccountMenu'
import { useLandingLinks } from './useLandingLinks'

export function SiteHeader() {
  const links = useLandingLinks()
  return (
    <header className="wrap site-header">
      <Link to="/" className="wordmark" aria-label="Pawfect home">
        Pawfect
      </Link>
      <div className="header-end">
        <nav aria-label="Main" className="site-nav t-small">
          {links.findSitter && (
            <Link to={links.findSitter} className="link link-nav">
              Find a sitter
            </Link>
          )}
          {links.becomeSitter && (
            <Link to={links.becomeSitter} className="link link-nav hide-on-phone">
              Become a sitter
            </Link>
          )}
          {links.dashboard && (
            <Link to={links.dashboard} className="link link-nav">
              Your dashboard
            </Link>
          )}
        </nav>
        <AccountMenu />
      </div>
    </header>
  )
}
