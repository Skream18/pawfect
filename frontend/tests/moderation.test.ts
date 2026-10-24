import { test, beforeEach } from 'node:test'
import assert from 'node:assert/strict'
const storage = new Map<string, string>()
Object.assign(globalThis, {
  localStorage: { getItem: (key: string) => storage.get(key) ?? null, setItem: (key: string, value: string) => storage.set(key, value) },
  window: { addEventListener() {} },
})
const { moderation, assertActive } = await import('../src/moderation/mock')
const { getDb, reset } = await import('../src/api/mock/store')
const { mockApi } = await import('../src/api/mock/mockApi')
const owner = { role: 'OWNER', userId: 'mei' } as const
const sitter = { role: 'SITTER', userId: 'wing' } as const
const admin = { role: 'ADMIN', userId: 'sam' } as const
beforeEach(() => reset())
const input = { userId: 'wing', reason: 'SERVICE_DISPUTE', details: 'The agreed care instructions were not followed.' } as const

test('validates reports and rejects duplicate pending reports', async () => {
  await assert.rejects(moderation.submit(owner, { ...input, details: '  ' }))
  await assert.rejects(moderation.submit(admin, input))
  await assert.rejects(moderation.submit(sitter, input))
  await moderation.submit(owner, input)
  await assert.rejects(moderation.submit(owner, input))
  assert.equal((await moderation.list(admin)).length, 1)
  assert.equal((await moderation.list(sitter)).length, 0)
})
test('only an admin can resolve; dismissal leaves the target unchanged and notifies reporter', async () => {
  const r = await moderation.submit(owner, input)
  await assert.rejects(moderation.resolve(owner, r.id, 'SUSPEND', 'Not allowed', false))
  await moderation.resolve(admin, r.id, 'DISMISS', 'No violation found.', false)
  assert.equal((await moderation.account(sitter)).suspended, false)
  assert.equal((await moderation.account(owner)).notices.length, 1)
  await assert.rejects(moderation.resolve(admin, r.id, 'SUSPEND', 'Already resolved', false))
})
test('warnings notify the target without suspending the account', async () => {
  const r = await moderation.submit(owner, input)
  await moderation.resolve(admin, r.id, 'WARN', 'Please follow agreed instructions.', false)
  assert.equal((await moderation.account(sitter)).suspended, false)
  assert.equal((await moderation.account(sitter)).notices.length, 1)
})
test('suspension blocks access and removes sitter from search', async () => {
  const r = await moderation.submit(owner, input)
  await moderation.resolve(admin, r.id, 'SUSPEND', 'Confirmed safety violation.', false)
  assert.throws(() => assertActive(sitter))
  await assert.rejects(moderation.submit(sitter, { ...input, userId: 'mei' }))
  assert.equal((await mockApi.listSitters(owner, {})).some(s => s.id === 'wing'), false)
  assert.doesNotThrow(() => assertActive(owner))
})
test('review removal recalculates averages and hides the average below three reviews', async () => {
  const initial = await mockApi.getSitter(owner, 'wing')
  assert.ok(initial.reviewCount >= 3)
  for (const review of initial.reviews.slice(0, initial.reviewCount - 2)) {
    const report = await moderation.submit(owner, { reviewId: review.id, reason: 'CONTENT_VIOLATION', details: 'Investigate this content.' })
    await moderation.resolve(admin, report.id, 'DISMISS', 'Content removed; no account sanction.', true)
  }
  const after = await mockApi.getSitter(owner, 'wing')
  assert.equal(after.reviewCount, 2)
  assert.equal(after.averageRating, undefined)
  assert.equal(after.reviews.some(r => r.removedAt), false)
})
test('reviews require the booking owner, completed stay, and integer rating', async () => {
  const completed = getDb().bookings.find(b => b.ownerId === 'mei' && b.status === 'COMPLETED' && !b.reviewLeft)!
  const pending = getDb().bookings.find(b => b.ownerId === 'mei' && b.status === 'PENDING')!
  assert.ok(completed); assert.ok(pending)
  await assert.rejects(mockApi.bookingAction(owner, pending.id, 'LEAVE_REVIEW', { rating: 5 }))
  await assert.rejects(mockApi.bookingAction({ role: 'OWNER', userId: 'kit' }, completed.id, 'LEAVE_REVIEW', { rating: 5 }))
  await assert.rejects(mockApi.bookingAction(owner, completed.id, 'LEAVE_REVIEW', { rating: 2.5 }))
  await mockApi.bookingAction(owner, completed.id, 'LEAVE_REVIEW', { rating: 5, comment: ' Great care. ' })
  const review = await mockApi.getBookingReview(owner, completed.id)
  assert.equal(review?.comment, 'Great care.')
  await assert.rejects(mockApi.bookingAction(owner, completed.id, 'LEAVE_REVIEW', { rating: 4 }))
  const report = await moderation.submit({ role: 'SITTER', userId: completed.sitterId }, { reviewId: review!.id, reason: 'CONTENT_VIOLATION', details: 'Review needs investigation.' })
  await moderation.resolve(admin, report.id, 'DISMISS', 'Removed after investigation.', true)
  await assert.rejects(mockApi.bookingAction(owner, completed.id, 'LEAVE_REVIEW', { rating: 4 }))
})
test('historical reviews cannot sanction an unrelated account', async () => {
  const review = getDb().reviews.find(r => r.bookingId.startsWith('bk-history'))!
  const report = await moderation.submit(owner, { reviewId: review.id, reason: 'CONTENT_VIOLATION', details: 'Historical content issue.' })
  assert.equal(report.reportedUserId, undefined)
  await assert.rejects(moderation.resolve(admin, report.id, 'SUSPEND', 'No linked account.', true))
  assert.equal(getDb().reviews.find(r => r.id === review.id)?.removedAt, undefined)
})
test('moderation persists alongside existing browser data and reset clears it', async () => {
  const bookingCount = getDb().bookings.length
  await moderation.submit(owner, input)
  const stored = JSON.parse(storage.get('pawfect.demo')!)
  assert.equal(stored.moderation.reports.length, 1)
  assert.equal(stored.bookings.length, bookingCount)
  reset()
  assert.equal((await moderation.list(admin)).length, 0)
})

const evidenceFile = () => ({ id: crypto.randomUUID(), name: 'evidence.pdf', type: 'application/pdf', size: 9, dataUrl: 'data:application/pdf;base64,JVBERi0xLjcK' })
test('evidence is validated, cloned, persisted, and restricted to reporter and admin', async () => {
  const attachment = evidenceFile()
  const report = await moderation.submit(owner, { ...input, evidence: [attachment] })
  attachment.name = 'changed.pdf'
  const listed = (await moderation.list(admin))[0]
  assert.equal(listed.evidence?.[0].name, 'evidence.pdf')
  listed.evidence![0].name = 'mutated.pdf'
  assert.equal((await moderation.list(owner))[0].evidence?.[0].name, 'evidence.pdf')
  assert.equal((await moderation.list(sitter)).length, 0)
  assert.equal(JSON.parse(storage.get('pawfect.demo')!).moderation.reports[0].evidence[0].dataUrl, report.evidence![0].dataUrl)
})
test('invalid evidence types, mismatched bytes, oversize files, and too many files are rejected', async () => {
  for (const evidence of [
    [{ ...evidenceFile(), type: 'text/html' }],
    [{ ...evidenceFile(), dataUrl: 'data:application/pdf;base64,PGh0bWw+' }],
    [{ ...evidenceFile(), size: 600000 }],
    Array.from({ length: 4 }, evidenceFile),
  ]) await assert.rejects(moderation.submit(owner, { ...input, evidence }))
  assert.equal((await moderation.list(admin)).length, 0)
})
test('failed evidence persistence rolls back the report without losing existing data', async () => {
  const original = localStorage.setItem
  const count = getDb().bookings.length
  localStorage.setItem = () => { throw new Error('QuotaExceededError') }
  try { await assert.rejects(moderation.submit(owner, { ...input, evidence: [evidenceFile()] }), /storage is full/); }
  finally { localStorage.setItem = original }
  assert.equal((await moderation.list(admin)).length, 0)
  assert.equal(getDb().bookings.length, count)
})
test('account history requires admin access and includes contextual events in date order', async () => {
  await assert.rejects(moderation.history(owner, 'wing'))
  await assert.rejects(moderation.accounts(sitter))
  await assert.rejects(moderation.history(admin, 'nonexistent'))
  const report = await moderation.submit(owner, { ...input, evidence: [evidenceFile()] })
  await moderation.resolve(admin, report.id, 'WARN', 'Follow the care instructions.', false)
  const history = await moderation.history(admin, 'wing')
  assert.equal(history.person.id, 'wing')
  for (const kind of ['BOOKING', 'PAYMENT', 'REVIEW', 'REPORT', 'MESSAGE', 'VERIFICATION']) assert.ok(history.activities.some(event => event.kind === kind), kind)
  assert.ok(history.activities.some(event => event.title === 'Investigation resolved' && event.details.includes('Follow the care instructions.')))
  assert.ok(history.activities.filter(event => event.kind === 'BOOKING').every(event => event.details.includes('Wing Chan')))
  assert.deepEqual(history.activities.map(event => event.at), [...history.activities.map(event => event.at)].sort().reverse())
  assert.equal(history.activities.some(event => event.title.toLowerCase().includes('password')), false)
})
test('failed moderation persistence rolls back account sanctions and review removal', async () => {
  const review = getDb().reviews.find(r => getDb().bookings.some(b => b.id === r.bookingId))!
  const report = await moderation.submit(sitter, { reviewId: review.id, reason: 'CONTENT_VIOLATION', details: 'Check this review.' })
  const original = localStorage.setItem
  localStorage.setItem = () => { throw new Error('QuotaExceededError') }
  try { await assert.rejects(moderation.resolve(admin, report.id, 'SUSPEND', 'Violation confirmed.', true)) }
  finally { localStorage.setItem = original }
  assert.equal((await moderation.list(admin))[0].status, 'PENDING')
  assert.equal(getDb().reviews.find(r => r.id === review.id)?.removedAt, undefined)
  assert.equal((await moderation.account({ role: 'OWNER', userId: report.reportedUserId! })).suspended, false)
})
