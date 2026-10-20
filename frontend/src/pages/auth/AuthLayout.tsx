import { Link, Navigate, Outlet, useSearchParams } from 'react-router-dom'
import { useAuth } from '../../auth/context'
import { landingFor } from '../../auth/homes'
import { Loader } from '../../components/Loader'
import { Photo } from '../../components/Photo'

const YEAR = new Date().getFullYear()

/** Sign-up and log-in screens: a tall photo on the left, the form on the right. Signed-in people pass through. */
export function AuthLayout() {
  const { user } = useAuth()
  const [params] = useSearchParams()

  if (user) return <Navigate to={landingFor(user, params.get('next'))} replace />

  return (
    <div className="auth">
      <div className="auth-photo">
        <Photo
          name="side-screen"
          widths={[640, 1069]}
          sizes="(min-width: 900px) 42vw, 100vw"
          alt="A dog and a cat peeking out from behind a pale blue wall"
          className="photo-bleed"
          priority
        />
      </div>
      <div className="auth-panel">
        <a href="#main" className="skip-link">
          Skip to content
        </a>
        <header className="auth-top">
          <Link to="/" className="wordmark" aria-label="Pawfect home">
            Pawfect
          </Link>
        </header>
        <main id="main" className="auth-main">
          {user === undefined ? <Loader /> : <Outlet />}
        </main>
        <footer className="auth-footer t-micro">
          <nav aria-label="Legal">
            <Link to="/help" className="link link-nav">Help</Link>
            <Link to="/terms" className="link link-nav">Terms of service</Link>
            <Link to="/privacy" className="link link-nav">Privacy policy</Link>
            <Link to="/cookies" className="link link-nav">Cookie policy</Link>
          </nav>
          <p>© {YEAR} Pawfect</p>
        </footer>
      </div>
    </div>
  )
}
