import { Link } from 'react-router-dom'
import { useActor } from '../../app/useActor'

/** Placeholder until Stage 3 (sitter application, dashboard, calendar, earnings). */
export default function SitterComingNext() {
  const actor = useActor()
  return (
    <div className="centered-state">
      <h1 className="t-h1">The sitter screens are next.</h1>
      <p className="t-body text-stone">
        You’re viewing as {actor.name}. The application, requests, calendar and earnings are built in the next stage.
      </p>
      <Link to="/owner" className="link">
        Look around as a pet owner instead
      </Link>
    </div>
  )
}
