import { CheckIcon } from './icons'

export function VerifiedMark() {
  return (
    <span className="verified">
      <span className="verified-tick">
        <CheckIcon size={12} />
      </span>
      Verified
    </span>
  )
}
