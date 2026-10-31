import { test } from 'node:test'
import assert from 'node:assert/strict'
Object.assign(globalThis, {
  localStorage: {getItem: () => null, setItem() {}}, window: {addEventListener() {}},
  document: {visibilityState: 'hidden', addEventListener() {}}, BroadcastChannel: undefined,
  setInterval: () => 0,
})
const { moderation } = await import('../src/moderation/client')
const { httpApi } = await import('../src/api/http/httpApi')
const actor = {role:'OWNER', userId:'mei'} as const
let calls: {url: string; init?: RequestInit}[] = []
function respond(value: unknown, status = 200) {
  calls = []
  globalThis.fetch = async (url, init) => { calls.push({url: String(url),init}); return new Response(status === 204 ? null : JSON.stringify(value),{status,headers:{'Content-Type':'application/json'}}) }
}
test('HTTP report submission strips local attachment IDs and sends actor identity', async () => {
  respond({id:'report'})
  await moderation.submit(actor,{userId:'wing',reason:'SAFETY_VIOLATION',details:'Details',evidence:[{id:'local-only',name:'p.pdf',type:'application/pdf',size:5,dataUrl:'data:application/pdf;base64,JVBERi0='}]})
  assert.equal(calls[0].url,'/api/reports')
  assert.equal(new Headers(calls[0].init?.headers).get('X-Pawfect-Actor'),'OWNER:mei')
  const body = JSON.parse(calls[0].init?.body as string)
  assert.equal(body.evidence[0].id,undefined)
  assert.equal(body.evidence[0].name,'p.pdf')
})
test('review feedback is sent to Java rather than saved only in the browser', async () => {
  respond({id:'booking',sitterId:'wing',ownerId:'mei',status:'COMPLETED',transactions:[]})
  await httpApi.bookingAction(actor,'booking','LEAVE_REVIEW',{rating:5,comment:'Good care.'})
  assert.equal(calls[0].url,'/api/bookings/booking/review')
  assert.deepEqual(JSON.parse(calls[0].init?.body as string),{rating:5,comment:'Good care.'})
})
test('legacy reviewed bookings return no fabricated feedback', async () => {
  respond({review:null,reviewRecorded:true})
  assert.equal(await httpApi.getBookingReview(actor,'legacy'),null)
  assert.equal(calls[0].url,'/api/bookings/legacy/review')
})
test('admin decisions carry the removal action and accept a no-content response', async () => {
  respond(null,204)
  await moderation.resolve({role:'ADMIN',userId:'sam'},'r/1','REMOVE_REVIEW','Violation.',true)
  assert.equal(calls[0].url,'/api/reports/r%2F1/resolve')
  assert.deepEqual(JSON.parse(calls[0].init?.body as string),{resolution:'REMOVE_REVIEW',decision:'Violation.',removeReview:true})
})
test('evidence downloads include authorization and reject unauthorized responses', async () => {
  respond('file')
  const file={id:'e',name:'p.pdf',size:5,type:'application/pdf'}
  assert.ok(await moderation.evidence(actor,file) instanceof Blob)
  assert.equal(new Headers(calls[0].init?.headers).get('X-Pawfect-Actor'),'OWNER:mei')
  respond({},403)
  await assert.rejects(moderation.evidence(actor,file),/access/)
})
test('server validation errors reach the reporting UI', async () => {
  respond({detail:'An open report already exists.'},409)
  await assert.rejects(moderation.submit(actor,{userId:'wing',reason:'SERVICE_DISPUTE',details:'Details'}),/already exists/)
})


test('Pawfect inbox uses server read receipts and sends an idempotent authorized read request', async () => {
  const {noticeConversation, noticeMessages, markNoticesRead} = await import('../src/messages/pawfectInbox')
  const storage = new Map<string,string>()
  const original = globalThis.localStorage
  Object.assign(globalThis, {localStorage: {getItem: (key: string) => storage.get(key) ?? null, setItem: (key: string, value: string) => storage.set(key,value)}})
  try {
    const notices = [
      {id:'new', userId:actor.userId, text:'Report resolved', createdAt:'2026-10-26T12:00:00Z',emailStatus:'PENDING'},
      {id:'old', userId:actor.userId, text:'Account update', createdAt:'2026-10-25T12:00:00Z',emailStatus:'SENT'},
    ] as import('../src/api/schema').NoticeView[]
    assert.equal(noticeConversation(actor,[]) ,null)
    assert.deepEqual(noticeMessages(notices).map(n => n.id),['old','new'])
    assert.equal(noticeConversation(actor,notices)?.unreadCount,2)
    assert.equal(noticeConversation(actor,notices)?.otherUserId,'pawfect')
    respond(null,204)
    assert.equal(await markNoticesRead(actor,notices),true)
    assert.equal(calls[0].url,'/api/account/messages/read')
    assert.deepEqual(JSON.parse(calls[0].init?.body as string).messageIds,['new','old'])
    assert.equal(await markNoticesRead(actor,notices),false)
    assert.equal(noticeConversation(actor,notices)?.unreadCount,0)
    assert.equal(noticeConversation({...actor,userId:'lin'},notices.map(n=>({...n,readAt:undefined})))?.unreadCount,2)
    const later = {...notices[0],id:'later',readAt:undefined,createdAt:'2026-10-27T12:00:00Z'}
    assert.equal(noticeConversation(actor,[...notices,later])?.unreadCount,1)
  } finally { Object.assign(globalThis,{localStorage:original}) }
})


test('account reads share in-flight work, isolate actors, expire and recover from failure', async () => {
  const {createAccountLoader} = await import('../src/api/accountStatus')
  let now = 100
  let calls = 0
  let complete!: (value: import('../src/api/schema').AccountView) => void
  const account = {suspended:false,notices:[]}
  const load = createAccountLoader(() => { calls++; return new Promise(resolve => {complete=resolve}) }, () => now)
  const first = load(actor)
  assert.equal(load(actor),first)
  assert.equal(calls,1)
  complete(account); await first
  await load(actor); assert.equal(calls,1)
  now += 1001
  const fresh=load(actor); assert.equal(calls,2); complete(account); await fresh
  const other=load({...actor,userId:'lin'}); assert.equal(calls,3); complete(account); await other
  let attempts=0
  const retry=createAccountLoader(async () => { if (++attempts===1) throw new Error('offline'); return account })
  await assert.rejects(retry(actor),/offline/)
  assert.deepEqual(await retry(actor),account)
})


test('review notices appear in the owner conversation without duplicating Pawfect updates', async () => {
  const {withReviewConversations,reviewMessages,noticeConversation,markNoticesRead}=await import('../src/messages/pawfectInbox')
  const sitter={role:'SITTER',userId:'wing'} as const
  const notice={id:'v2:review:r:wing',userId:'wing',reviewId:'r',senderUserId:'mei',text:'Automatic review update',createdAt:'2026-10-26T12:00:00Z',emailStatus:'PENDING',attempts:0}
  const notices=[notice]
  const threads=withReviewConversations(sitter,[],notices)
  assert.equal(threads.length,1);assert.equal(threads[0].otherUserId,'mei');assert.equal(threads[0].unreadCount,1)
  assert.equal(noticeConversation(sitter,notices),null)
  assert.equal(reviewMessages(sitter,'mei',threads[0].id,notices)[0].automaticReview,true)
  assert.equal(reviewMessages(sitter,'lin',threads[0].id,notices).length,0)
  assert.equal(withReviewConversations({...sitter,userId:'ravi'},[],notices).length,0)
  const existing={id:'existing-chat',ownerId:'mei',sitterId:'wing',otherUserId:'mei',unreadCount:2,updatedAt:'2026-10-25T12:00:00Z'}
  const merged=withReviewConversations(sitter,[existing],notices)
  assert.equal(merged.length,1);assert.equal(merged[0].id,'existing-chat');assert.equal(merged[0].unreadCount,3)
  assert.equal(existing.unreadCount,2)
})


test('owners see their own automatic review message without unread count or cross-sitter mixing', async () => {
  const {withReviewConversations,reviewMessages}=await import('../src/messages/pawfectInbox')
  const owner={role:'OWNER',userId:'mei'} as const
  const notices=[
    {id:'wing-notice',userId:'wing',reviewId:'r1',senderUserId:'mei',text:'Wing review',createdAt:'2026-10-26T12:00:00Z',emailStatus:'PENDING',attempts:0},
    {id:'ravi-notice',userId:'ravi',reviewId:'r2',senderUserId:'mei',text:'Ravi review',createdAt:'2026-10-26T13:00:00Z',emailStatus:'PENDING',attempts:0},
  ]
  const threads=withReviewConversations(owner,[],notices)
  assert.equal(threads.length,2)
  const wing=threads.find(c=>c.otherUserId==='wing')!
  assert.equal(wing.ownerId,'mei');assert.equal(wing.sitterId,'wing');assert.equal(wing.unreadCount,0)
  const messages=reviewMessages(owner,'mei',wing.id,notices,'wing')
  assert.equal(messages.length,1);assert.equal(messages[0].fromUserId,'mei');assert.equal(messages[0].text,'Wing review')
  assert.equal(withReviewConversations({role:'OWNER',userId:'lin'},[],notices).length,0)
})


test('report pagination passes status and page without loading all reports', async () => {
  respond({items:[],total:0,pendingCount:0,resolvedCount:0,page:2,size:20,hasNext:false})
  await moderation.page(actor,'RESOLVED',2)
  assert.equal(calls[0].url,'/api/reports/page?status=RESOLVED&page=2&size=20')
})
test('follow-up submission sends a stable request ID and strips local evidence IDs', async () => {
  respond({id:'saved'})
  await moderation.addFollowup(actor,'report','More information',[{id:'local',name:'p.pdf',type:'application/pdf',size:5,dataUrl:'data:application/pdf;base64,JVBERi0='}],'request-id')
  const body=JSON.parse(calls[0].init?.body as string)
  assert.equal(calls[0].url,'/api/reports/report/followups');assert.equal(body.clientRequestId,'request-id');assert.equal(body.evidence[0].id,undefined)
})
test('a failed read-receipt request leaves messages unread for retry', async () => {
  const {markNoticesRead}=await import('../src/messages/pawfectInbox')
  respond({detail:'Unavailable'},503)
  const notices=[{id:'message',userId:actor.userId,createdAt:'2026-10-28T00:00:00Z',text:'Update',emailStatus:'PENDING',attempts:0}]
  await assert.rejects(markNoticesRead(actor,notices))
  assert.equal((notices[0] as {readAt?:string}).readAt,undefined)
})
