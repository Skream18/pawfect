import { Link, useLocation } from 'react-router-dom'
import { Photo } from '../../components/Photo'

const CHOICES = [
  {
    to: 'owner',
    title: 'I’m a pet owner',
    copy: 'Find a verified sitter, book a stay and get updates while you’re away.',
    photo: { name: 'lap-cat-dog', widths: [547] },
  },
  {
    to: 'sitter',
    title: 'I want to be a pet sitter',
    copy: 'Pass our ID and background checks, then take stays and get paid after each one.',
    photo: { name: 'park-retriever', widths: [585] },
  },
]

/** Step 0 of sign-up: owner or sitter. One email holds one account type, so this choice sticks. */
export default function RegisterChoice() {
  const { search } = useLocation()
  return (
    <div className="auth-form">
      <div className="auth-head">
        <h1 className="auth-title">Join Pawfect</h1>
        <p className="auth-sub">How will you use Pawfect? Each email can be used for one account type.</p>
      </div>
      <ul className="role-cards" role="list">
        {CHOICES.map((c) => (
          <li key={c.to}>
            <Link to={`/register/${c.to}${search}`} className="role-card">
              <Photo name={c.photo.name} widths={c.photo.widths} sizes="(min-width: 900px) 220px, 45vw" alt="" ratio="3/2" />
              <span className="role-card-title">{c.title}</span>
              <span className="t-small role-card-copy">{c.copy}</span>
              <span className="t-small role-card-go" aria-hidden="true">
                Continue →
              </span>
            </Link>
          </li>
        ))}
      </ul>
      <p className="t-small auth-switch">
        Already have an account?{' '}
        <Link to={`/login${search}`} className="link-inline">
          Log in
        </Link>
      </p>
    </div>
  )
}
