import { Link, useLocation } from 'react-router-dom'
import { SiteHeader } from './landing/SiteHeader'

export default function NotBuilt() {
  const { pathname } = useLocation()

  return (
    <>
      <SiteHeader />
      <main className="wrap not-built">
        <h1 className="t-h1">This page isn’t built yet.</h1>
        <p className="t-lead text-stone">
          <code>{pathname}</code> is planned for a later build step. The landing page and the style guide are ready to
          review.
        </p>
        <p className="not-built-links">
          <Link to="/" className="btn btn-primary">
            Go to the home page
          </Link>
          <Link to="/styleguide" className="link">
            Open the style guide
          </Link>
        </p>
      </main>
    </>
  )
}
