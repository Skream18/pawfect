import type { Reason, Resolution as ApiResolution } from '../api/schema'
export const reportReasons = {
  SERVICE_DISPUTE: 'Service dispute',
  SAFETY_VIOLATION: 'Safety violation',
  CONTENT_VIOLATION: 'Content violation',
} as const satisfies Record<Reason, string>
export type ReportReason = Reason
export type Resolution = ApiResolution
export interface EvidenceAttachment { id: string; name: string; type: string; size: number; dataUrl?: string }
export interface ReportInput { reviewId?: string; userId?: string; reason: ReportReason; details: string; evidence?: EvidenceAttachment[] }
export interface Report {
  id: string; reporterId: string; reporterName: string; reportedUserId?: string; targetName: string
  evidence?: EvidenceAttachment[]
  reviewId?: string; reviewText?: string; rating?: number; reason: ReportReason; details: string
  createdAt: string; status: 'PENDING' | 'RESOLVED'; resolution?: Resolution
  decision?: string; resolvedAt?: string; resolvedBy?: string; reviewRemoved?: boolean
}
export interface Notice { id: string; userId: string; text: string; createdAt: string }
export interface ModerationState { reports: Report[]; suspendedIds: string[]; notices: Notice[] }
