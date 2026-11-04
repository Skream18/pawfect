// Reporting remains unavailable in the live UI until its backend endpoints are implemented.
export const moderationAvailable = false
// Browser-only adapter. Move these rules behind authenticated endpoints for production.
import { ApiError, type Actor } from '../api/errors'
import { validateEvidence } from './evidence'
import { accountHistory } from './history'
import { getDb, now, save } from '../api/mock/store'
import { reportReasons, type Report, type ReportInput, type Resolution } from './types'

const state = () => getDb().moderation ??= { reports: [], suspendedIds: [], notices: [] }
const timestamp = () => new Date(now()).toISOString()
const nameOf = (id: string) => getDb().people.find(p => p.id === id)?.name ?? id
export function assertActive(actor: Actor) {
  if (state().suspendedIds.includes(actor.userId)) throw new ApiError(403, 'Your account is suspended. Contact Pawfect support.')
}
function admin(actor: Actor) {
  if (actor.role !== 'ADMIN') throw new ApiError(403, 'Only admins can handle reports.')
  assertActive(actor)
}
export const moderation = {
  async history(actor: Actor, userId: string) { admin(actor); return accountHistory(userId) },
  async accounts(actor: Actor) {
    admin(actor)
    return getDb().people.map(person => ({ ...person, suspended: state().suspendedIds.includes(person.id) }))
      .sort((a,b) => a.name.localeCompare(b.name))
  },
  async account(actor: Actor) {
    return { suspended: state().suspendedIds.includes(actor.userId), notices: state().notices.filter(n => n.userId === actor.userId) }
  },
  async list(actor: Actor): Promise<Report[]> {
    return state().reports.filter(r => actor.role === 'ADMIN' || r.reporterId === actor.userId)
      .map(r => structuredClone(r)).sort((a,b) => b.createdAt.localeCompare(a.createdAt))
  },
  async submit(actor: Actor, input: ReportInput): Promise<Report> {
    assertActive(actor)
    if (!['OWNER', 'SITTER'].includes(actor.role)) throw new ApiError(403, 'Only owners and sitters can submit reports.')
    if (!Object.hasOwn(reportReasons, input.reason) || !input.details.trim()) throw new ApiError(400, 'Choose a reason and describe what happened.')
    if (input.details.trim().length > 3000) throw new ApiError(400, 'Keep report details within 3,000 characters.')
    if (!!input.reviewId === !!input.userId) throw new ApiError(400, 'Choose one review or user to report.')
    validateEvidence(input.evidence ?? [])
    const db = getDb()
    const review = input.reviewId ? db.reviews.find(r => r.id === input.reviewId && !r.removedAt) : undefined
    if (input.reviewId && !review) throw new ApiError(404, 'This review is no longer available.')
    const authorId = review ? db.bookings.find(b => b.id === review.bookingId)?.ownerId : undefined
    const targetId = review ? authorId : input.userId
    if (!review && (!targetId || !db.people.some(p => p.id === targetId))) throw new ApiError(404, 'User not found.')
    if (!review && targetId === actor.userId) throw new ApiError(400, 'You cannot report yourself.')
    if (state().reports.some(r => r.status === 'PENDING' && r.reporterId === actor.userId &&
      (review ? r.reviewId === review.id : !r.reviewId && r.reportedUserId === targetId))) {
      throw new ApiError(409, 'You already have an open report for this item.')
    }
    const report: Report = {
      evidence: structuredClone(input.evidence ?? []),
      id: crypto.randomUUID(), reporterId: actor.userId, reporterName: nameOf(actor.userId),
      reportedUserId: targetId, targetName: review?.ownerName ?? nameOf(targetId!),
      reviewId: review?.id, reviewText: review?.comment, rating: review?.rating,
      reason: input.reason, details: input.details.trim(), createdAt: timestamp(), status: 'PENDING',
    }
    state().reports.push(report)
    try { save({ requirePersistence: true }) }
    catch (error) { state().reports = state().reports.filter(r => r.id !== report.id); throw error }
    return structuredClone(report)
  },
  async resolve(actor: Actor, id: string, resolution: Resolution, decision: string, removeReview: boolean) {
    admin(actor)
    const report = state().reports.find(r => r.id === id)
    if (!report) throw new ApiError(404, 'Report not found.')
    if (report.status !== 'PENDING') throw new ApiError(409, 'This report has already been resolved.')
    if (!['DISMISS','WARN','SUSPEND'].includes(resolution) || !decision.trim()) throw new ApiError(400, 'Select an outcome and explain the decision.')
    if (decision.trim().length > 2000) throw new ApiError(400, 'Keep the decision within 2,000 characters.')
    if (resolution !== 'DISMISS' && !report.reportedUserId) throw new ApiError(400, 'This historical review has no linked account. Dismiss the report or remove the review without an account sanction.')
    if (resolution === 'DISMISS' && removeReview && !report.reviewId) throw new ApiError(400, 'There is no review to remove.')
    const before = structuredClone(getDb())
    if (removeReview && report.reviewId) {
      const review = getDb().reviews.find(r => r.id === report.reviewId)
      if (!review) throw new ApiError(404, 'Review not found.')
      review.removedAt = timestamp()
    }
    if (resolution === 'SUSPEND' && report.reportedUserId) state().suspendedIds = [...new Set([...state().suspendedIds, report.reportedUserId])]
    Object.assign(report, { status: 'RESOLVED', resolution, decision: decision.trim(), resolvedAt: timestamp(), resolvedBy: actor.userId, reviewRemoved: removeReview && !!report.reviewId })
    const outcome = [removeReview ? 'The review was removed.' : '', resolution === 'DISMISS' ? 'No account action was taken.' : resolution === 'WARN' ? 'A warning was issued.' : 'The account was suspended.'].filter(Boolean).join(' ')
    state().notices.push({ id: crypto.randomUUID(), userId: report.reporterId, text: `Your report was resolved. ${outcome} ${decision.trim()}`, createdAt: timestamp() })
    if (report.reportedUserId && (resolution !== 'DISMISS' || removeReview)) state().notices.push({ id: crypto.randomUUID(), userId: report.reportedUserId, text: `${outcome} ${decision.trim()}`, createdAt: timestamp() })
    try { save({ requirePersistence: true }) }
    catch (error) { Object.assign(getDb(), before); throw error }
  },
}
