/*
 * MOCK SERVER ONLY. A mirror of the Java verification rules (backend/.../verification/VerificationState), so the
 * mock can fill in VerificationApplicationView.allowedActions. Screens never import this; delete it when the
 * real backend is wired in.
 */
import { ApiError, type Actor } from '../errors'
import { verificationActionValues } from '../types'
import type { BackgroundCheckView, VerificationAction, VerificationStatus } from '../types'

export interface ApplicationRecord {
  id: string
  sitterId: string
  status: VerificationStatus
  documents: string[]
  submittedAt: string
  claimedBy?: string
  revisionNote?: string
  revisionDeadline?: string
  rejectionReason?: string
  reapplyAfter?: string
  decidedAt?: string
  backgroundChecks: BackgroundCheckView[]
}

interface Rule {
  action: VerificationAction
  role: Actor['role']
  guard?: (a: ApplicationRecord, actor: Actor) => boolean
  to?: VerificationStatus
}

const latest = (a: ApplicationRecord) => a.backgroundChecks[a.backgroundChecks.length - 1]
const claimant = (a: ApplicationRecord, actor: Actor) => a.claimedBy === actor.userId

const RULES: Record<VerificationStatus, Rule[]> = {
  SUBMITTED: [{ action: 'START_REVIEW', role: 'ADMIN', to: 'UNDER_REVIEW' }],
  UNDER_REVIEW: [
    { action: 'START_BACKGROUND_CHECK', role: 'ADMIN', guard: (a, u) => claimant(a, u) && latest(a)?.status !== 'PENDING' },
    {
      action: 'RECORD_BACKGROUND_CHECK_RESULT',
      role: 'ADMIN',
      guard: (a, u) => claimant(a, u) && latest(a)?.status === 'PENDING' && latest(a)?.method === 'MANUAL',
    },
    { action: 'REQUEST_REVISION', role: 'ADMIN', guard: claimant, to: 'REVISION_REQUESTED' },
    { action: 'APPROVE', role: 'ADMIN', guard: (a, u) => claimant(a, u) && latest(a)?.status === 'PASSED', to: 'APPROVED' },
    { action: 'REJECT', role: 'ADMIN', guard: claimant, to: 'REJECTED' },
  ],
  REVISION_REQUESTED: [{ action: 'RESUBMIT', role: 'SITTER', to: 'SUBMITTED' }],
  APPROVED: [],
  REJECTED: [],
}

function isParty(a: ApplicationRecord, actor: Actor) {
  if (actor.role === 'SITTER') return actor.userId === a.sitterId
  return actor.role === 'ADMIN'
}

const permits = (rule: Rule, a: ApplicationRecord, actor: Actor) =>
  rule.role === actor.role && isParty(a, actor) && (rule.guard?.(a, actor) ?? true)

export function allowedApplicationActions(a: ApplicationRecord, actor: Actor) {
  const allowed = new Set(RULES[a.status].filter((r) => permits(r, a, actor)).map((r) => r.action))
  return verificationActionValues.filter((x) => allowed.has(x))
}

export function applyApplication(a: ApplicationRecord, actor: Actor, action: VerificationAction) {
  const rule = RULES[a.status].find((r) => r.action === action && permits(r, a, actor))
  if (!rule) throw new ApiError(409, `${action} is not allowed for ${actor.role} from ${a.status}`)
  if (rule.to) a.status = rule.to
}
