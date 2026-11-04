import type { DirectMessage, Message, Person, PetType, Review } from '../provisional'
import type { BackgroundCheckView, FailureReason, PaymentMethod, TransactionView } from '../types'
import {
  type BookingRecord,
  hkd,
  paymentDeadlineFor,
  replyDeadlineFor,
  stayEnd,
  stayStart,
  totalOf,
  quote,
} from './rules'
import { DAY, HOUR, addDays, hkDate, iso } from './time'
import type { ApplicationRecord } from './verificationRules'

export interface SitterRecord {
  id: string
  name: string
  districtId: string
  bio: string
  skills: string[]
  petTypes: PetType[]
  nightlyRateMinor: number
  radiusKm: number
  approved: boolean
  unavailableDates: string[]
}

export interface ConversationRecord {
  id: string
  ownerId: string
  sitterId: string
  createdAt: string
  /** When each participant last read the thread, by user id. */
  readAt: Record<string, string>
}

import type { ModerationState } from '../../moderation/types'

export interface Db {
  moderation?: ModerationState
  version: number
  clockOffsetMs: number
  paymentOutcome: 'SUCCEED' | 'INSUFFICIENT_FUNDS'
  photoCursor: number
  people: Person[]
  sitters: SitterRecord[]
  bookings: BookingRecord[]
  reviews: Review[]
  messages: Message[]
  applications: ApplicationRecord[]
  conversations: ConversationRecord[]
  directMessages: DirectMessage[]
}

export const DB_VERSION = 4


const PEOPLE: Person[] = [
  { id: 'mei', name: 'Mei Lam' },
  { id: 'kit', name: 'Kit Wong' },
  { id: 'ada', name: 'Ada Cheung' },
  { id: 'revan', name: 'Revan' },
  { id: 'lin', name: 'Lin' },
  { id: 'shahmeer', name: 'Shahmeer' },
  { id: 'wing', name: 'Wing Chan' },
  { id: 'daniel', name: 'Daniel Ho' },
  { id: 'omar', name: 'Omar Siddiqui' },
  { id: 'grace', name: 'Grace Leung' },
  { id: 'priya', name: 'Priya Nair' },
  { id: 'hana', name: 'Hana Sato' },
  { id: 'ivy', name: 'Ivy Tsang' },
  { id: 'tom', name: 'Tom Fung' },
  { id: 'joe', name: 'Joe Lau' },
  { id: 'lena', name: 'Lena Kwok' },
  { id: 'ravi', name: 'Ravi Menon' },
  { id: 'sam', name: 'Sam Yip' },
]

const SITTERS: Omit<SitterRecord, 'unavailableDates'>[] = [
  {
    id: 'wing',
    name: 'Wing Chan',
    districtId: 'tai-hang',
    bio: 'I work from home in Tai Hang and have shared my flat with two cats for nine years. I keep to your routine, send a photo after every meal and walk dogs along the Tai Hang Road path.',
    skills: ['Gives ear and eye drops', 'Cats who hide from visitors', 'Senior pets'],
    petTypes: ['CAT', 'DOG'],
    nightlyRateMinor: 22_000,
    radiusKm: 5,
    approved: true,
  },
  {
    id: 'daniel',
    name: 'Daniel Ho',
    districtId: 'kowloon-city',
    bio: 'Former vet nurse. Happy with medication schedules, post-surgery rest and dogs who pull on the lead. I live five minutes from Kowloon Walled City Park.',
    skills: ['Gives injections', 'Post-surgery care', 'Large dogs'],
    petTypes: ['DOG', 'CAT', 'SMALL_ANIMAL'],
    nightlyRateMinor: 18_000,
    radiusKm: 6,
    approved: true,
  },
  {
    id: 'omar',
    name: 'Omar Siddiqui',
    districtId: 'kennedy-town',
    bio: 'Runner and early riser. Your dog gets a long harbourfront walk before 8 am and an evening one after dinner. I also look after birds; I keep two budgies myself.',
    skills: ['Energetic dogs', 'Birds', 'Early morning walks'],
    petTypes: ['DOG', 'BIRD'],
    nightlyRateMinor: 20_000,
    radiusKm: 4,
    approved: true,
  },
  {
    id: 'grace',
    name: 'Grace Leung',
    districtId: 'sai-kung',
    bio: 'House with a fenced garden in Sai Kung. Best for dogs who need space and cats who like a quiet room of their own.',
    skills: ['Fenced garden', 'Anxious dogs', 'Multi-pet homes'],
    petTypes: ['DOG', 'CAT'],
    nightlyRateMinor: 24_000,
    radiusKm: 8,
    approved: true,
  },
  {
    id: 'priya',
    name: 'Priya Nair',
    districtId: 'tseung-kwan-o',
    bio: 'I grew up with rabbits and guinea pigs and still have two. Calm home, no other dogs.',
    skills: ['Rabbits and guinea pigs', 'Hand-feeding', 'Quiet home'],
    petTypes: ['SMALL_ANIMAL', 'CAT'],
    nightlyRateMinor: 16_000,
    radiusKm: 5,
    approved: true,
  },
  {
    id: 'hana',
    name: 'Hana Sato',
    districtId: 'sha-tin',
    bio: 'New to Pawfect after years of looking after neighbours’ cats in Sha Tin. Flexible hours and happy to do two visits a day.',
    skills: ['Shy cats', 'Two visits a day'],
    petTypes: ['CAT'],
    nightlyRateMinor: 15_000,
    radiusKm: 7,
    approved: true,
  },
  {
    id: 'ivy',
    name: 'Ivy Tsang',
    districtId: 'wan-chai',
    bio: '',
    skills: [],
    petTypes: [],
    nightlyRateMinor: 18_000,
    radiusKm: 5,
    approved: false,
  },
  ...(
    [
      ['tom', 'north-point', 'Dog walker on weekends for three years. I live by the Quarry Bay promenade.', ['Leash training', 'Two dogs at once'], ['DOG']],
      ['joe', 'mong-kok', 'Grew up with cats and now foster kittens for a local shelter.', ['Kittens', 'Bottle feeding'], ['CAT']],
      ['lena', 'sai-ying-pun', 'Retired teacher with a quiet flat and lots of time for slow walks.', ['Senior dogs', 'Medication schedules'], ['DOG', 'CAT']],
      ['ravi', 'tsim-sha-tsui', 'Student who loves dogs and is home most evenings.', ['Evening walks'], ['DOG']],
    ] as [string, string, string, string[], PetType[]][]
  ).map(([id, districtId, bio, skills, petTypes]) => ({
    id,
    name: PEOPLE.find((p) => p.id === id)!.name,
    districtId,
    bio,
    skills,
    petTypes,
    nightlyRateMinor: 17_000,
    radiusKm: 4,
    approved: false,
  })),
]

let seq = 0
const id = (prefix: string) => `${prefix}-${(++seq).toString(36)}`

function txn(
  bookingId: string,
  kind: TransactionView['kind'],
  amountMinor: number,
  status: TransactionView['status'],
  at: number,
  method?: PaymentMethod,
  failureReason?: FailureReason,
): TransactionView {
  return { id: id('tx'), bookingId, kind, method, amount: hkd(amountMinor), status, failureReason, createdAt: iso(at), updatedAt: iso(at) }
}

export function seed(now: number): Db {
  seq = 0
  const today = hkDate(now)
  const bookings: BookingRecord[] = []
  const messages: Message[] = []
  const reviews: Review[] = []
  const rate = (sitterId: string) => SITTERS.find((s) => s.id === sitterId)!.nightlyRateMinor
  const name = (personId: string) => PEOPLE.find((p) => p.id === personId)!.name.split(' ')[0]

  const system = (b: BookingRecord, at: number, text: string) =>
    messages.push({ id: id('msg'), bookingId: b.id, kind: 'SYSTEM', text, sentAt: iso(at) })
  const say = (b: BookingRecord, from: string, at: number, text: string) =>
    messages.push({ id: id('msg'), bookingId: b.id, fromUserId: from, kind: 'TEXT', text, sentAt: iso(at) })

  function request(bookingId: string, ownerId: string, sitterId: string, pets: string, startIn: number, nights: number, sentAt: number, instructions?: string) {
    const startDate = addDays(today, startIn)
    const b: BookingRecord = {
      id: bookingId,
      ownerId,
      sitterId,
      pets,
      instructions,
      startDate,
      endDate: addDays(startDate, nights),
      nightlyRateMinor: rate(sitterId),
      status: 'PENDING',
      sentAt,
      replyDeadline: replyDeadlineFor(sentAt, startDate),
      reviewLeft: false,
      transactions: [],
    }
    bookings.push(b)
    system(b, sentAt, 'Request sent.')
    if (instructions) say(b, ownerId, sentAt + 30_000, instructions)
    return b
  }
  function confirm(b: BookingRecord, at: number) {
    b.status = 'CONFIRMED'
    b.confirmedAt = at
    b.paymentDeadline = paymentDeadlineFor(at, b.startDate)
    system(b, at, `${name(b.sitterId)} accepted.`)
  }
  function pay(b: BookingRecord, at: number, method: PaymentMethod = 'CARD') {
    b.transactions.push(txn(b.id, 'BOOKING_CHARGE', totalOf(b).amountMinor, 'SUCCEEDED', at, method))
    system(b, at, method === 'CARD' ? 'Paid by card.' : 'Paid with WeChat Pay.')
  }
  function checkIn(b: BookingRecord, at: number) {
    b.status = 'IN_PROGRESS'
    b.checkedInAt = at
    system(b, at, `${name(b.sitterId)} checked in.`)
  }
  function complete(b: BookingRecord, at: number, payout: TransactionView['status']) {
    b.status = 'COMPLETED'
    b.completedAt = at
    b.transactions.push(txn(b.id, 'SITTER_PAYOUT', quote(b.nightlyRateMinor, b.startDate, b.endDate).subtotal.amountMinor, payout, at))
    system(b, at, `${name(b.sitterId)} checked out. The stay is complete.`)
  }
  function review(b: BookingRecord, at: number, rating: number, comment?: string) {
    b.reviewLeft = true
    reviews.push({ id: id('rv'), bookingId: b.id, sitterId: b.sitterId, ownerName: name(b.ownerId), rating, comment, createdAt: iso(at) })
  }

  // Mei's bookings: one or more in every status.
  const pending = request('bk-1001', 'mei', 'wing', 'Bao and Mochi', 10, 3, now - 2 * HOUR, 'Bao pulls on the lead. Mochi needs her ear drops at night.')
  say(pending, 'mei', now - 2 * HOUR + 60_000, 'Hi Wing, are you free for these dates? Mochi is shy at first but warms up quickly.')

  request('bk-1002', 'kit', 'wing', 'Luna', 11, 1, now - HOUR)

  const unpaid = request('bk-1003', 'mei', 'daniel', 'Bao', 20, 2, now - 6 * HOUR)
  confirm(unpaid, now - 3 * HOUR)

  const failed = request('bk-1004', 'mei', 'omar', 'Bao', 25, 2, now - 8 * HOUR)
  confirm(failed, now - 5 * HOUR)
  failed.transactions.push(txn(failed.id, 'BOOKING_CHARGE', totalOf(failed).amountMinor, 'FAILED', now - 4 * HOUR, 'CARD', 'INSUFFICIENT_FUNDS'))
  system(failed, now - 4 * HOUR, 'Payment failed: insufficient funds. Nothing was charged.')

  const paid = request('bk-1005', 'mei', 'grace', 'Bao and Mochi', 30, 3, now - 2 * DAY)
  confirm(paid, now - 2 * DAY + 3 * HOUR)
  pay(paid, now - 2 * DAY + 4 * HOUR, 'WECHAT_PAY')

  const stayStartsAt = Date.parse(`${addDays(today, -1)}T00:00:00+08:00`)
  const stay = request('bk-1006', 'mei', 'wing', 'Mochi', -1, 3, stayStartsAt - 5 * DAY, 'Mochi eats twice a day, half a pouch each time.')
  confirm(stay, stayStartsAt - 5 * DAY + 2 * HOUR)
  pay(stay, stayStartsAt - 5 * DAY + 3 * HOUR)
  checkIn(stay, stayStartsAt + 9 * HOUR)
  say(stay, 'wing', stayStartsAt + 9 * HOUR + 10 * 60_000, 'Settled in. Mochi went straight under the bed, as you said she would.')
  say(stay, 'mei', stayStartsAt + 10 * HOUR, 'Ha, classic. Thank you for checking in.')
  messages.push({
    id: id('msg'),
    bookingId: stay.id,
    fromUserId: 'wing',
    kind: 'PHOTO',
    text: 'Both of us on the sofa. She came out for the brush.',
    media: { name: 'sitter-sofa', widths: [640, 678], alt: 'A dog and a cat being stroked on the sofa' },
    sentAt: iso(stayStartsAt + 20 * HOUR),
  })
  messages.push({
    id: id('msg'),
    bookingId: stay.id,
    fromUserId: 'wing',
    kind: 'VIDEO',
    text: 'Afternoon nap.',
    media: { name: 'lap-cat-dog', widths: [547], alt: 'Video still: a cat resting beside someone on the sofa', durationSeconds: 12 },
    sentAt: iso(now - 3 * HOUR),
  })

  const reviewed = request('bk-1007', 'mei', 'daniel', 'Bao', -21, 3, now - 26 * DAY)
  confirm(reviewed, now - 26 * DAY + HOUR)
  pay(reviewed, now - 26 * DAY + 2 * HOUR)
  checkIn(reviewed, stayStart(reviewed) + 8 * HOUR)
  complete(reviewed, stayEnd(reviewed) - 6 * HOUR, 'SUCCEEDED')
  review(reviewed, stayEnd(reviewed) + DAY, 5, 'Daniel sent photos every morning and evening and noticed Bao limping before I did.')

  const toReview = request('bk-1008', 'mei', 'omar', 'Bao and Mochi', -6, 4, now - 12 * DAY)
  confirm(toReview, now - 12 * DAY + HOUR)
  pay(toReview, now - 12 * DAY + 2 * HOUR)
  checkIn(toReview, stayStart(toReview) + 8 * HOUR)
  complete(toReview, stayEnd(toReview) - 8 * HOUR, 'PROCESSING')

  const declined = request('bk-1009', 'mei', 'grace', 'Mochi', 40, 2, now - 3 * DAY)
  declined.status = 'DECLINED'
  declined.declineReason = 'SITTER_DECLINED'
  system(declined, now - 3 * DAY + 5 * HOUR, 'Grace declined this request.')

  const datesTaken = request('bk-1010', 'mei', 'hana', 'Mochi', 12, 2, now - 30 * HOUR)
  datesTaken.status = 'DECLINED'
  datesTaken.declineReason = 'DATES_UNAVAILABLE'
  system(datesTaken, now - 28 * HOUR, 'Hana accepted another booking for these dates, so this request was declined.')

  const expired = request('bk-1011', 'mei', 'priya', 'Bao and Mochi', 8, 2, now - 2 * DAY)
  expired.status = 'EXPIRED'
  system(expired, expired.replyDeadline, 'This request expired because Priya didn’t reply within 24 hours.')

  const withdrawn = request('bk-1012', 'mei', 'hana', 'Mochi', 15, 2, now - DAY)
  withdrawn.status = 'CANCELLED'
  withdrawn.cancellationReason = 'OWNER_WITHDREW'
  system(withdrawn, now - 20 * HOUR, 'Mei withdrew this request.')

  const refunded = request('bk-1013', 'mei', 'daniel', 'Bao', 18, 2, now - 4 * DAY)
  confirm(refunded, now - 4 * DAY + 2 * HOUR)
  pay(refunded, now - 4 * DAY + 3 * HOUR)
  refunded.status = 'CANCELLED'
  refunded.cancellationReason = 'OWNER_CANCELLED'
  const charge = refunded.transactions[0]
  refunded.transactions.push(txn(refunded.id, 'REFUND', charge.amount.amountMinor, 'SUCCEEDED', now - DAY, charge.method))
  system(refunded, now - DAY - HOUR, 'Mei cancelled this booking. A full refund went back to the card.')

  // Kit and Ada cover the payment states Mei's bookings don't: a charge still processing, a refund still on
  // its way, and a refund that failed.
  const processing = request('bk-1019', 'kit', 'daniel', 'Luna', 16, 2, now - 7 * HOUR)
  confirm(processing, now - 5 * HOUR)
  processing.transactions.push(txn(processing.id, 'BOOKING_CHARGE', totalOf(processing).amountMinor, 'PROCESSING', now - 20 * 60_000, 'CARD'))

  const refunding = request('bk-1020', 'ada', 'grace', 'Pepper', 22, 3, now - 3 * DAY)
  confirm(refunding, now - 3 * DAY + HOUR)
  pay(refunding, now - 3 * DAY + 2 * HOUR, 'WECHAT_PAY')
  refunding.status = 'CANCELLED'
  refunding.cancellationReason = 'SITTER_CANCELLED'
  refunding.transactions.push(txn(refunding.id, 'REFUND', totalOf(refunding).amountMinor, 'PROCESSING', now - 2 * HOUR, 'WECHAT_PAY'))
  system(refunding, now - 2 * HOUR, 'Grace cancelled this booking. A full refund is on its way to the original payment method.')

  const refundFailed = request('bk-1021', 'kit', 'omar', 'Luna', 28, 2, now - 5 * DAY)
  confirm(refundFailed, now - 5 * DAY + HOUR)
  pay(refundFailed, now - 5 * DAY + 2 * HOUR)
  refundFailed.status = 'CANCELLED'
  refundFailed.cancellationReason = 'OWNER_CANCELLED'
  refundFailed.transactions.push(
    txn(refundFailed.id, 'REFUND', totalOf(refundFailed).amountMinor, 'FAILED', now - DAY, 'CARD', 'PROVIDER_UNAVAILABLE'),
  )
  system(refundFailed, now - DAY, 'The refund couldn’t reach the card provider. Pawfect support will retry it.')

  // Other owners' bookings, so sitters have calendars and earnings.
  const ada = request('bk-1014', 'ada', 'wing', 'Pepper', 34, 3, now - DAY)
  confirm(ada, now - DAY + 2 * HOUR)
  pay(ada, now - DAY + 3 * HOUR, 'WECHAT_PAY')

  const kitPast = request('bk-1015', 'kit', 'wing', 'Luna', -30, 2, now - 36 * DAY)
  confirm(kitPast, now - 36 * DAY + HOUR)
  pay(kitPast, now - 36 * DAY + 2 * HOUR)
  checkIn(kitPast, stayStart(kitPast) + 9 * HOUR)
  complete(kitPast, stayEnd(kitPast) - 6 * HOUR, 'SUCCEEDED')
  review(kitPast, stayEnd(kitPast) + DAY, 5, 'Luna came home calmer than she left.')

  const adaPast = request('bk-1016', 'ada', 'wing', 'Pepper', -52, 4, now - 58 * DAY)
  confirm(adaPast, now - 58 * DAY + HOUR)
  pay(adaPast, now - 58 * DAY + 2 * HOUR, 'WECHAT_PAY')
  checkIn(adaPast, stayStart(adaPast) + 9 * HOUR)
  complete(adaPast, stayEnd(adaPast) - 5 * HOUR, 'SUCCEEDED')
  review(adaPast, stayEnd(adaPast) + DAY, 4, 'Lovely updates. Pepper was a little overfed.')

  const wingDeclined = request('bk-1017', 'kit', 'wing', 'Luna', 26, 2, now - 4 * DAY)
  wingDeclined.status = 'DECLINED'
  wingDeclined.declineReason = 'SITTER_DECLINED'
  system(wingDeclined, now - 4 * DAY + 6 * HOUR, 'Wing declined this request.')

  const wingExpired = request('bk-1018', 'ada', 'wing', 'Pepper', 14, 2, now - 3 * DAY)
  wingExpired.status = 'EXPIRED'
  system(wingExpired, wingExpired.replyDeadline, 'This request expired because Wing didn’t reply within 24 hours.')

  // Older reviews from stays before these bookings, so ratings cross (or don't cross) the three-review line.
  const history: [string, number, string | undefined][] = [
    ['wing', 5, 'Wing kept to our routine exactly.'],
    ['wing', 5, undefined],
    ['wing', 5, 'Our cat usually hides from everyone. Not from Wing.'],
    ['daniel', 4, 'Very thorough with the medication chart.'],
    ['daniel', 5, 'Calm with our nervous rescue.'],
    ['omar', 5, 'Two long walks a day, as promised.'],
    ['omar', 4, undefined],
    ['omar', 5, 'Our budgie Kiwi has never been so chatty.'],
    ['omar', 4, 'Reliable and calm.'],
    ['grace', 5, 'Biscuit loved the garden.'],
    ['grace', 5, undefined],
    ['priya', 5, 'Our rabbits were in great hands.'],
  ]
  history.forEach(([sitterId, rating, comment], i) =>
    reviews.push({
      id: id('rv'),
      bookingId: `bk-history-${i}`,
      sitterId,
      ownerName: ['Sam', 'Jo', 'Alex', 'Chris', 'Pat', 'Lee', 'Max', 'Ren', 'Kai', 'Bo', 'Fai', 'Yan'][i],
      rating,
      comment,
      createdAt: iso(now - (60 + i * 9) * DAY),
    }),
  )

  const check = (status: BackgroundCheckView['status'], at: number): BackgroundCheckView => ({
    id: id('bg'),
    method: 'MANUAL',
    status,
    startedAt: iso(at),
    completedAt: status === 'PENDING' ? undefined : iso(at + DAY),
  })
  const docs = (who: string) => [`hkid-${who}.pdf`, `address-proof-${who}.pdf`]
  const approved = (sitterId: string, ago: number): ApplicationRecord => ({
    id: `va-${sitterId}`,
    sitterId,
    status: 'APPROVED',
    documents: docs(sitterId),
    submittedAt: iso(now - ago * DAY),
    claimedBy: 'sam',
    decidedAt: iso(now - (ago - 3) * DAY),
    backgroundChecks: [check('PASSED', now - (ago - 1) * DAY)],
  })
  const applications: ApplicationRecord[] = [
    ...['wing', 'daniel', 'omar', 'grace', 'priya', 'hana'].map((s, i) => approved(s, 120 - i * 15)),
    { id: 'va-tom', sitterId: 'tom', status: 'SUBMITTED', documents: docs('tom'), submittedAt: iso(now - 5 * HOUR), backgroundChecks: [] },
    {
      id: 'va-joe',
      sitterId: 'joe',
      status: 'UNDER_REVIEW',
      documents: docs('joe'),
      submittedAt: iso(now - 3 * DAY),
      claimedBy: 'sam',
      backgroundChecks: [check('PENDING', now - 2 * DAY)],
    },
    {
      id: 'va-lena',
      sitterId: 'lena',
      status: 'REVISION_REQUESTED',
      documents: docs('lena'),
      submittedAt: iso(now - 4 * DAY),
      claimedBy: 'sam',
      revisionNote: 'The proof of address is cut off at the bottom. Please upload the full page, dated within the last three months.',
      revisionDeadline: addDays(today, 6),
      backgroundChecks: [],
    },
    {
      id: 'va-ravi',
      sitterId: 'ravi',
      status: 'REJECTED',
      documents: docs('ravi'),
      submittedAt: iso(now - 20 * DAY),
      claimedBy: 'sam',
      rejectionReason: 'The background check didn’t pass, so we can’t approve this application.',
      reapplyAfter: addDays(today, 70),
      decidedAt: iso(now - 15 * DAY),
      backgroundChecks: [check('FAILED', now - 18 * DAY)],
    },
  ]

  // Direct messages: owners asking sitters questions before (or between) bookings.
  const conversations: ConversationRecord[] = []
  const directMessages: DirectMessage[] = []
  function conversation(ownerId: string, sitterId: string, lines: [from: string, at: number, text: string][], readBy: Record<string, number>) {
    const c: ConversationRecord = { id: id('dm'), ownerId, sitterId, createdAt: iso(lines[0][1]), readAt: {} }
    for (const [user, at] of Object.entries(readBy)) c.readAt[user] = iso(at)
    for (const [from, at, text] of lines) directMessages.push({ id: id('dmm'), conversationId: c.id, fromUserId: from, text, sentAt: iso(at) })
    conversations.push(c)
  }
  conversation(
    'mei',
    'daniel',
    [
      ['mei', now - 2 * DAY, 'Hi Daniel, Mochi had a dental operation last week and needs pain medicine twice a day. Is that something you’re comfortable with?'],
      ['daniel', now - 2 * DAY + 35 * 60_000, 'Hi Mei, yes, no problem at all. I gave post-op medicine every day when I was a vet nurse. Is it a liquid or a tablet?'],
      ['mei', now - DAY, 'A liquid, with a syringe. She isn’t a fan.'],
      ['daniel', now - 3 * HOUR, 'Most cats aren’t! A towel wrap and a treat straight after usually does it. Happy to meet you both before you book if that helps.'],
    ],
    { mei: now - DAY, daniel: now - 3 * HOUR },
  )
  conversation(
    'mei',
    'grace',
    [
      ['mei', now - 6 * DAY, 'Hi Grace, is your garden fence high enough for a dog who jumps? Bao has cleared a metre before.'],
      ['grace', now - 6 * DAY + 2 * HOUR, 'It’s 1.5 metres all the way round, and I’m always out there with them. He’ll be fine.'],
      ['mei', now - 6 * DAY + 3 * HOUR, 'Perfect, thank you!'],
    ],
    { mei: now - 6 * DAY + 3 * HOUR, grace: now - 6 * DAY + 3 * HOUR },
  )
  conversation(
    'kit',
    'wing',
    [['kit', now - 5 * HOUR, 'Hi Wing, Luna hides under the bed whenever someone new comes over. Have you looked after cats like that before?']],
    { kit: now - 5 * HOUR },
  )
  conversation(
    'ada',
    'wing',
    [
      ['ada', now - 9 * DAY, 'Hi Wing, are you around over Chinese New Year? Pepper would love to stay with you again.'],
      ['wing', now - 9 * DAY + HOUR, 'Hi Ada! I’ve blocked a couple of days, but most of it is free. Send me a request with your dates and I’ll check.'],
      ['ada', now - 9 * DAY + 90 * 60_000, 'Will do, thanks.'],
    ],
    { ada: now - 9 * DAY + 90 * 60_000, wing: now - 9 * DAY + 90 * 60_000 },
  )

  return {
    version: DB_VERSION,
    clockOffsetMs: 0,
    paymentOutcome: 'SUCCEED',
    photoCursor: 0,
    people: PEOPLE,
    sitters: SITTERS.map((s) => ({ ...s, unavailableDates: s.id === 'wing' ? [addDays(today, 18), addDays(today, 19)] : [] })),
    bookings,
    reviews,
    messages,
    applications,
    conversations,
    directMessages,
  }
}
