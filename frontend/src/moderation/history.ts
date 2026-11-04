import { ApiError } from '../api/errors'
import { getDb } from '../api/mock/store'
export type ActivityKind = 'BOOKING' | 'PAYMENT' | 'REVIEW' | 'REPORT' | 'MESSAGE' | 'VERIFICATION'
export interface Activity { id: string; kind: ActivityKind; at: string; title: string; details: string }
export function accountHistory(userId: string) {
  const db = getDb()
  const person = db.people.find(p => p.id === userId)
  if (!person) throw new ApiError(404, 'No account history is available for this user.')
  const name = (id: string) => db.people.find(p => p.id === id)?.name ?? id
  const activities: Activity[] = []
  const add = (id: string, kind: ActivityKind, at: string | number | undefined, title: string, details: string) => {
    if (at !== undefined) activities.push({ id, kind, at: new Date(at).toISOString(), title, details })
  }
  const bookings = db.bookings.filter(b => b.ownerId === userId || b.sitterId === userId)
  const bookingIds = new Set(bookings.map(b => b.id))
  for (const b of bookings) {
    const context = `${b.id}: ${name(b.ownerId)} with ${name(b.sitterId)}. ${b.startDate} to ${b.endDate}. Current status: ${b.status}.`
    add(`${b.id}:request`, 'BOOKING', b.sentAt, 'Booking requested', context)
    add(`${b.id}:confirm`, 'BOOKING', b.confirmedAt, 'Booking confirmed', context)
    add(`${b.id}:checkin`, 'BOOKING', b.checkedInAt, 'Stay checked in', context)
    add(`${b.id}:complete`, 'BOOKING', b.completedAt, 'Stay completed', context)
    for (const transaction of b.transactions) add(transaction.id, 'PAYMENT', transaction.createdAt, transaction.kind.replaceAll('_', ' '), `${context} HKD ${(transaction.amount.amountMinor / 100).toFixed(2)}. Current transaction status: ${transaction.status}.`)
  }
  for (const review of db.reviews) {
    const author = db.bookings.find(b => b.id === review.bookingId)?.ownerId
    if (review.sitterId !== userId && author !== userId) continue
    const context = `${review.bookingId}: ${review.ownerName} reviewed ${name(review.sitterId)}, ${review.rating}/5 stars. ${review.comment ?? '(No comment)'}`
    add(review.id, 'REVIEW', review.createdAt, author === userId ? 'Review written' : 'Review received', context)
    add(`${review.id}:removed`, 'REVIEW', review.removedAt, 'Review removed by moderation', context)
  }
  for (const report of db.moderation?.reports ?? []) {
    if (report.reporterId === userId || report.reportedUserId === userId) add(report.id, 'REPORT', report.createdAt, report.reporterId === userId ? 'Report submitted' : 'Account or content reported', `${report.reason}: ${report.reporterName} reported ${report.targetName}. ${report.details} Evidence files: ${report.evidence?.length ?? 0}.`)
    if (report.reporterId === userId || report.reportedUserId === userId || report.resolvedBy === userId) add(`${report.id}:decision`, 'REPORT', report.resolvedAt, 'Investigation resolved', `${report.resolution ?? ''}${report.reviewRemoved ? '; review removed' : ''}. ${report.decision ?? ''} Decided by ${report.resolvedBy ? name(report.resolvedBy) : 'admin'}.`)
  }
  for (const message of db.messages.filter(m => bookingIds.has(m.bookingId))) add(message.id, 'MESSAGE', message.sentAt, message.fromUserId ? `Booking message from ${name(message.fromUserId)}` : 'Booking system update', `${message.bookingId}: ${message.text ?? message.media?.alt ?? message.kind}`)
  const conversations = db.conversations.filter(c => c.ownerId === userId || c.sitterId === userId)
  const conversationIds = new Set(conversations.map(c => c.id))
  for (const c of conversations) add(`${c.id}:opened`, 'MESSAGE', c.createdAt, 'Conversation opened', `${name(c.ownerId)} and ${name(c.sitterId)}`)
  for (const message of db.directMessages.filter(m => conversationIds.has(m.conversationId))) add(message.id, 'MESSAGE', message.sentAt, `Direct message from ${name(message.fromUserId)}`, message.text)
  for (const application of db.applications.filter(a => a.sitterId === userId)) {
    add(application.id, 'VERIFICATION', application.submittedAt, 'Verification application submitted', `Current status: ${application.status}. Documents: ${application.documents.length}.${application.revisionNote ? ` Revision requested: ${application.revisionNote}` : ''}${application.rejectionReason ? ` Rejection reason: ${application.rejectionReason}` : ''}`)
    for (const check of application.backgroundChecks) add(check.id, 'VERIFICATION', check.completedAt ?? check.startedAt, 'Background check', `${check.method}: ${check.status}`)
    add(`${application.id}:decision`, 'VERIFICATION', application.decidedAt, 'Verification decision', application.status)
  }
  return {
    person: { ...person }, role: db.sitters.some(s => s.id === userId) ? 'SITTER' : bookings.some(b => b.ownerId === userId) ? 'OWNER' : userId === 'sam' ? 'ADMIN' : 'UNKNOWN',
    suspended: db.moderation?.suspendedIds.includes(userId) ?? false,
    bookingCount: bookings.length,
    activities: activities.sort((a,b) => b.at.localeCompare(a.at) || a.id.localeCompare(b.id)),
  }
}
