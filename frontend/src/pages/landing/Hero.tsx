import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Photo } from '../../components/Photo'
import { useLandingLinks } from './useLandingLinks'

/** The hero's background photos, in order. Add or swap entries here; each shows for SLIDE_MS. */
const BACKGROUNDS = [
  { name: 'hand-and-cat', widths: [640, 1200] },
  { name: 'cat-dog-nose', widths: [640, 740] },
]
const SLIDE_MS = 10_000

function HeroBackground() {
  const [current, setCurrent] = useState(0)

  useEffect(() => {
    if (BACKGROUNDS.length < 2) return
    const timer = window.setInterval(() => setCurrent((i) => (i + 1) % BACKGROUNDS.length), SLIDE_MS)
    return () => window.clearInterval(timer)
  }, [])

  return (
    <div className="hero-bg" aria-hidden="true">
      {BACKGROUNDS.map((bg, i) => (
        <div key={bg.name} className="hero-bg-slide" data-active={i === current}>
          <Photo name={bg.name} widths={bg.widths} sizes="100vw" alt="" className="photo-bleed" priority={i === 0} />
        </div>
      ))}
    </div>
  )
}

export function Hero() {
  const links = useLandingLinks()
  return (
    <section aria-labelledby="hero-title" className="hero">
      <HeroBackground />
      <div data-reveal="load" data-reveal-y="120" className="wrap hero-copy">
        <h1 id="hero-title" data-reveal-item className="t-display-xl hero-title">
          Your trusted in-home pet care companions
        </h1>
        <div className="hero-side">
          <p data-reveal-item className="t-lead">
            Every Pawfect sitter is ID and background-checked before they appear in search. During the stay, updates
            arrive in the app.
          </p>
          <div data-reveal-item className="hero-actions">
            {links.findSitter && (
              <Link to={links.findSitter} className="btn btn-primary">
                Find a sitter
              </Link>
            )}
            {links.dashboard && (
              <Link to={links.dashboard} className="btn btn-primary">
                Go to your dashboard
              </Link>
            )}
            {links.becomeSitter && (
              <Link to={links.becomeSitter} className="link">
                Become a sitter
              </Link>
            )}
          </div>
        </div>
      </div>
    </section>
  )
}
