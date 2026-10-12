import { Link } from 'react-router-dom'
import { Photo } from '../../components/Photo'
import { useLandingLinks } from './useLandingLinks'

export function ForSitters() {
  const links = useLandingLinks()
  // Owners can't also sit with the same email, so they don't get the button.
  const apply = links.becomeSitter ?? (links.dashboard === '/sitter' ? '/sitter' : null)
  return (
    <section aria-labelledby="sitters-title" className="moss-band">
      <div data-reveal className="wrap sitters-grid">
        <div className="sitters-copy">
          <h2 id="sitters-title" data-reveal-item className="t-h1">
            Look after pets near you, on days you choose.
          </h2>
          <p data-reveal-item className="t-body">
            Set your nightly rate, how far you’ll travel and the days you’re free. Requests arrive with the pet’s details,
            and you have 24 hours to accept or decline. You’re paid into your bank account after each completed stay.
          </p>
          <p data-reveal-item className="t-small on-moss-muted">
            You’ll need photo ID and proof of address to apply. A Pawfect admin reviews every application before your
            profile goes live.
          </p>
          {apply && (
            <div data-reveal-item>
              <Link to={apply} className="btn btn-inverse">
                Apply to sit
              </Link>
            </div>
          )}
        </div>
        <div data-reveal-item data-scale-photo className="sitters-photo">
          <Photo
            name="park-retriever"
            widths={[585]}
            ratio="3/2"
            sizes="(min-width: 1024px) 560px, 100vw"
            alt="A man kneeling in a park, holding a golden retriever’s face"
          />
        </div>
      </div>
    </section>
  )
}
