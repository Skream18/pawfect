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
        <h2 id="checks-title" data-reveal-item className="t-h1 checks-title">
          Before anyone appears in search
        </h2>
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
