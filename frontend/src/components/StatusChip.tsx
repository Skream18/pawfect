import type { ReactNode } from 'react'
import { ActiveIcon, CheckIcon, ClockIcon, DoneIcon, ReturnIcon, StopIcon } from './icons'

export type StatusTone = 'pending' | 'ok' | 'active' | 'done' | 'stop' | 'refunded'

const icons: Record<StatusTone, ReactNode> = {
  pending: <ClockIcon size={14} />,
  ok: <CheckIcon size={14} />,
  active: <ActiveIcon size={14} />,
  done: <DoneIcon size={14} />,
  stop: <StopIcon size={14} />,
  refunded: <ReturnIcon size={14} />,
}

export function StatusChip({ tone, children }: { tone: StatusTone; children: ReactNode }) {
  return (
    <span className={`chip chip-${tone}`}>
      {icons[tone]}
      {children}
    </span>
  )
}
