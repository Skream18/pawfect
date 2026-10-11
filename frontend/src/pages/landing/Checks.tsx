import { Photo } from '../../components/Photo'

const checks = [
  {
    title: 'Photo ID and proof of address',
    body: 'Every sitter uploads both. A Pawfect admin reviews them by hand.',
  },
  {
    title: 'A background check',
    body: 'Run before a sitter is approved, either by our team or through a background-check provider.',
  },
  {
    title: 'Approved sitters only',
    body: 'Profiles stay out of search until every check is done. Approved sitters carry a Verified mark.',
  },
  {
    title: 'Reviews from real stays',
    body: 'Only owners with a completed booking can review a sitter. A sitter’s average rating appears once they have three reviews.',
  },
]

export function Checks() {
  return (
    <section id="checks" aria-labelledby="checks-title" className="wrap section checks">
      <div data-reveal className="checks-grid">
        <div className="checks-aside">
          <h2 id="checks-title" data-reveal-item className="t-h1 checks-title">
            How we check every sitter
          </h2>
          <div data-reveal-item data-scale-photo className="checks-photo">
            <Photo
              name="hand-and-cat"
              widths={[640, 1200]}
              ratio="16/9"
              sizes="(min-width: 1024px) 40vw, 100vw"
              alt="A ginger cat leaning into a hand, eyes closed"
            />
          </div>
        </div>
        <ul className="checks-list">
          {checks.map((c) => (
            <li key={c.title} data-reveal-item>
              <h3 className="t-h3">{c.title}</h3>
              <p className="t-body text-stone">{c.body}</p>
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}
