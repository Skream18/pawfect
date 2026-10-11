export function Loader({ label = 'Loading' }: { label?: string }) {
  return (
    <span role="status" className="inline-block">
      <span className="paw-loader" aria-hidden="true" />
      <span className="sr-only">{label}</span>
    </span>
  )
}
