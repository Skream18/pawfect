import { Link } from 'react-router-dom'
import { Photo } from '../../components/Photo'

export function Hero() {
  return (
    <section aria-labelledby="hero-title" className="hero">
      <div data-reveal="load" className="wrap hero-copy">
        <h1 id="hero-title" data-reveal-item className="t-display-xl hero-title">
          Your trusted in-home pet care companions
        </h1>
        <div className="hero-side">
          <p data-reveal-item className="t-lead">
            Every Pawfect sitter is ID and background-checked before they appear in search. During the stay, updates
            arrive in the app.
          </p>
          <div data-reveal-item className="hero-actions">
            <Link to="/owner/search" className="btn btn-primary">
              Find a sitter
            </Link>
            <Link to="/sitter" className="link">
              Become a sitter
            </Link>
          </div>
        </div>
      </div>
      <div data-scale-photo className="hero-photo">
        <Photo
          name="cat-dog-nose"
          widths={[640, 740]}
          sizes="100vw"
          alt="A tabby cat and a dog meeting nose to nose outdoors"
          className="photo-bleed"
          priority
        />
      </div>
    </section>
  )
}
