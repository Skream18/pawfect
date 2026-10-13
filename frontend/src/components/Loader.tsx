/** `page` centres the paws on the screen while a whole page loads; `inline` centres them in the surrounding panel. */
export function Loader({ label = 'Loading', variant = 'page' }: { label?: string; variant?: 'page' | 'inline' }) {
  return (
    <span role="status" className={variant === 'page' ? 'loader-page' : 'loader-inline'}>
      <span className="paw-loader" aria-hidden="true" />
      <span className="sr-only">{label}</span>
    </span>
  )
}
