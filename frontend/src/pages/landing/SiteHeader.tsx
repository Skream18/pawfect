import { Link } from 'react-router-dom'

export function SiteHeader() {
  return (
    <header className="wrap site-header">
      <Link to="/" className="wordmark" aria-label="Pawfect home">
        Pawfect
      </Link>
      <nav aria-label="Main" className="site-nav t-small">
        <Link to="/search" className="link link-nav hide-on-phone">
          Find a sitter
        </Link>
        <Link to="/become-a-sitter" className="link link-nav hide-on-phone">
          Become a sitter
        </Link>
        <Link to="/login" className="link link-nav">
          Log in
        </Link>
      </nav>
    </header>
  )
}
