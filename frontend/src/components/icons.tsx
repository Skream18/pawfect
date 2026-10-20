type IconProps = { size?: number }

const base = (size: number) => ({
  width: size,
  height: size,
  viewBox: '0 0 16 16',
  fill: 'none',
  stroke: 'currentColor',
  strokeWidth: 1.6,
  strokeLinecap: 'round' as const,
  strokeLinejoin: 'round' as const,
  'aria-hidden': true,
})

export const CheckIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <path d="M3.5 8.5l3 3 6-7" />
  </svg>
)

export const ClockIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <circle cx="8" cy="8" r="5.75" />
    <path d="M8 4.75V8l2.25 1.5" />
  </svg>
)

export const ActiveIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <circle cx="8" cy="8" r="5.75" />
    <circle cx="8" cy="8" r="2" fill="currentColor" stroke="none" />
  </svg>
)

export const StopIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <path d="M4.5 4.5l7 7M11.5 4.5l-7 7" />
  </svg>
)

export const ReturnIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <path d="M6 4L3 7l3 3" />
    <path d="M3 7h6.5a3.5 3.5 0 010 7H8" />
  </svg>
)

export const DoneIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <circle cx="8" cy="8" r="5.75" />
    <path d="M5.5 8.25l1.75 1.75L10.75 6.5" />
  </svg>
)

export const UserIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <circle cx="8" cy="5.5" r="2.75" />
    <path d="M2.75 13.75c.6-2.6 2.75-4.25 5.25-4.25s4.65 1.65 5.25 4.25" />
  </svg>
)

export const EyeIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <path d="M1.5 8s2.4-4.5 6.5-4.5S14.5 8 14.5 8s-2.4 4.5-6.5 4.5S1.5 8 1.5 8z" />
    <circle cx="8" cy="8" r="2" />
  </svg>
)

export const EyeOffIcon = ({ size = 16 }: IconProps) => (
  <svg {...base(size)}>
    <path d="M6.2 3.8A6.6 6.6 0 0 1 8 3.5c4.1 0 6.5 4.5 6.5 4.5a11 11 0 0 1-1.9 2.4M4.1 4.9C2.4 6.1 1.5 8 1.5 8S3.9 12.5 8 12.5c1.2 0 2.2-.4 3.1-.9M2.5 2.5l11 11" />
  </svg>
)
