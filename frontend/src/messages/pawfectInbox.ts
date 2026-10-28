import { send } from '../api/http/httpApi'
import { loadAccountStatus } from '../api/accountStatus'
import type { Actor } from '../api/errors'
import type { NoticeView } from '../api/schema'
import type { ConversationView, DirectMessage } from '../api/provisional'

export const PAWFECT_THREAD = 'pawfect-updates'
export async function markNoticesRead(actor: Actor, notices: NoticeView[]): Promise<boolean> {
  const pending = notices.filter(n => n.userId === actor.userId && n.senderUserId !== actor.userId && !n.readAt)
  if (!pending.length) return false
  for (let i=0;i<pending.length;i+=100) await send('/api/account/messages/read',actor,{method:'POST',body:JSON.stringify({messageIds:pending.slice(i,i+100).map(n=>n.id)})})
  for (const n of pending) n.readAt=new Date().toISOString()
  loadAccountStatus.invalidate(actor)
  return true
}
export function noticeMessages(notices: NoticeView[]): DirectMessage[] {
  return notices.filter(n => !n.reviewId).map(n => ({ id: n.id, conversationId: PAWFECT_THREAD, fromUserId: 'pawfect', text: n.text, sentAt: n.createdAt }))
    .sort((a, b) => a.sentAt.localeCompare(b.sentAt) || a.id.localeCompare(b.id))
}
export function noticeConversation(actor: Actor, notices: NoticeView[]): ConversationView | null {
  const messages = noticeMessages(notices)
  const lastMessage = messages.at(-1)
  if (!lastMessage) return null
  return { id: PAWFECT_THREAD, ownerId: actor.userId, sitterId: 'pawfect', otherUserId: 'pawfect', lastMessage,
    updatedAt: lastMessage.sentAt, unreadCount: notices.filter(n => !n.reviewId && !n.readAt).length }
}

export const REVIEW_THREAD_PREFIX = 'review-updates:'
export function reviewMessages(actor: Actor, ownerId: string, conversationId: string, notices: NoticeView[], sitterId = actor.userId): DirectMessage[] {
  return notices.filter(n => n.reviewId && n.senderUserId === ownerId && n.userId === sitterId && (n.userId === actor.userId || n.senderUserId === actor.userId))
    .map(n => ({id:n.id, conversationId, fromUserId:ownerId, text:n.text, sentAt:n.createdAt, readAt:n.readAt, automaticReview:true}))
}
export function withReviewConversations(actor: Actor, threads: ConversationView[], notices: NoticeView[]): ConversationView[] {
  const result = threads.map(c => ({...c}))
  const pairs = new Map<string, {ownerId:string; sitterId:string}>()
  for (const n of notices) {
    if (n.reviewId && n.senderUserId && (n.userId===actor.userId || n.senderUserId===actor.userId)) {
      pairs.set(JSON.stringify([n.senderUserId,n.userId]),{ownerId:n.senderUserId,sitterId:n.userId})
    }
  }
  for (const {ownerId,sitterId} of pairs.values()) {
    const otherUserId=ownerId===actor.userId ? sitterId : ownerId
    let thread = result.find(c => c.ownerId === ownerId && c.sitterId === sitterId)
    if (!thread) {
      thread = {id:REVIEW_THREAD_PREFIX+encodeURIComponent(otherUserId),ownerId,sitterId,otherUserId,unreadCount:0,updatedAt:''}
      result.push(thread)
    }
    const messages=reviewMessages(actor,ownerId,thread.id,notices,sitterId).sort((a,b) => a.sentAt.localeCompare(b.sentAt))
    const latest=messages.at(-1)
    if (latest && latest.sentAt >= thread.updatedAt) {thread.lastMessage=latest;thread.updatedAt=latest.sentAt}
    thread.unreadCount += messages.filter(m => m.fromUserId!==actor.userId && !m.readAt).length
  }
  return result
}
