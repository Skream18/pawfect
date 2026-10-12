import { Link } from 'react-router-dom'

const columns = [
  {
    title: 'Pet owners',
    links: [
      { to: '/owner/search', label: 'Find a sitter' },
      { to: '#checks', label: 'How sitters are checked' },
    ],
  },
  {
    title: 'Sitters',
    links: [
      { to: '/sitter', label: 'Apply to sit' },
    ],
  },
  {
    title: 'Pawfect',
    links: [
      { to: '/admin', label: 'Staff: verify sitters' },
      { to: '/privacy', label: 'Privacy' },
      { to: '/terms', label: 'Terms' },
    ],
  },
]

export function SiteFooter() {
  return (
    <footer className="moss-band site-footer">
      <div data-reveal className="wrap">
        <p data-reveal-item className="t-display footer-line">Peace of mind while you’re away.</p>
        <div data-reveal-item className="footer-cols">
          {columns.map((col) => (
            <nav key={col.title} aria-label={col.title}>
              <h2 className="t-small font-semibold">{col.title}</h2>
              <ul className="t-small">
                {col.links.map((l) => (
                  <li key={l.label}>
                    {l.to.startsWith('#') ? (
                      <a href={l.to} className="link">
                        {l.label}
                      </a>
                    ) : (
                      <Link to={l.to} className="link">
                        {l.label}
                      </Link>
                    )}
                  </li>
                ))}
              </ul>
            </nav>
          ))}
        </div>
        <div data-reveal-item className="footer-legal t-small on-moss-muted">
          <p>Personal data is handled under Hong Kong’s Personal Data (Privacy) Ordinance.</p>
          <p>© 2026 Pawfect</p>
        </div>
      </div>
    </footer>
  )
}
