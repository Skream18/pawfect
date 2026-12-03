import { loadAccountStatus } from '../api/accountStatus'
import type { Actor } from '../api/errors'
import { changed, send } from '../api/http/httpApi'
import type { EvidenceAttachment, ReportInput, Resolution } from './types'
import type { ReportView, Person, History, ReportPage, FollowupPage, FollowupView } from '../api/schema'
export const moderationAvailable = true
export const moderation = {
  emailSetup: (actor: Actor) => send<{configured: boolean; guidance: string}>('/api/admin/email/status', actor),
  testEmail: (actor: Actor, id: string) => send<{status: string; message: string}>(`/api/admin/email/test/${encodeURIComponent(id)}`, actor, {method: 'POST'}),
  account: (actor: Actor) => loadAccountStatus(actor),
  list: (actor: Actor) => send<ReportView[]>('/api/reports', actor),
  page: (actor: Actor, status: 'PENDING'|'RESOLVED', page=0, size=20, targetUserId?: string) => {
    const params=new URLSearchParams({status,page:String(page),size:String(size)})
    if (targetUserId) params.set('targetUserId',targetUserId)
    return send<ReportPage>(`/api/reports/page?${params}`,actor)
  },
  followups: (actor: Actor,id: string,page=0) => send<FollowupPage>(`/api/reports/${encodeURIComponent(id)}/followups?page=${page}&size=10`,actor),
  async addFollowup(actor: Actor,id: string,text: string,evidence: EvidenceAttachment[],clientRequestId: string) {
    const result=await send<FollowupView>(`/api/reports/${encodeURIComponent(id)}/followups`,actor,{method:'POST',body:JSON.stringify({text,clientRequestId,evidence:evidence.map(({name,type,size,dataUrl})=>({name,type,size,dataUrl}))})})
    changed();return result
  },
  accounts: (actor: Actor) => send<Person[]>('/api/admin/accounts', actor),
  async deleteAccount(actor: Actor, id: string) {
    await send(`/api/admin/accounts/${encodeURIComponent(id)}`, actor, { method: 'DELETE' })
    changed()
  },
  history: (actor: Actor, id: string) => send<History>(`/api/admin/accounts/${encodeURIComponent(id)}/history`, actor),
  async submit(actor: Actor, input: ReportInput) {
    const result = await send<ReportView>('/api/reports', actor, { method: 'POST', body: JSON.stringify({ ...input, evidence: input.evidence?.map(({name,type,size,dataUrl}) => ({name,type,size,dataUrl})) }) })
    changed(); return result
  },
  async resolve(actor: Actor, id: string, resolution: Resolution, decision: string, removeReview: boolean) {
    await send(`/api/reports/${encodeURIComponent(id)}/resolve`, actor, { method: 'POST', body: JSON.stringify({resolution,decision,removeReview}) })
    changed()
  },
  async evidence(actor: Actor, file: Pick<EvidenceAttachment, 'id'>) {
    const response = await fetch(`/api/reports/evidence/${encodeURIComponent(file.id)}`, {headers: {'X-Pawfect-Actor': `${actor.role}:${actor.userId}`}})
    if (!response.ok) throw new Error('Evidence could not be loaded. You may not have access.')
    return response.blob()
  },
}
