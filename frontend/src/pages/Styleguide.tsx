import type { ReactNode } from 'react'
import { Button } from '../components/Button'
import { Field } from '../components/Field'
import { Loader } from '../components/Loader'
import { Photo } from '../components/Photo'
import { StatusChip, type StatusTone } from '../components/StatusChip'
import { VerifiedMark } from '../components/VerifiedMark'

const core = [
  { name: 'Bone', token: '--bone', hex: '#F7F4EF', role: 'Page base', note: 'Base for all ratios below', dark: false },
  { name: 'Paper', token: '--paper', hex: '#FFFDF9', role: 'Raised surfaces in the app', note: 'Cards, sheets, chat', dark: false },
  { name: 'Ink', token: '--ink', hex: '#1C1A17', role: 'Text and primary icons', note: '15.8:1 on bone', dark: true },
  { name: 'Stone', token: '--stone', hex: '#6B645B', role: 'Secondary text', note: '5.3:1 on bone', dark: true },
  { name: 'Kiln', token: '--kiln', hex: '#A9542F', role: 'Primary action, wordmark, links, focus ring and progress', note: 'White on kiln 5.3:1', dark: true },
  { name: 'Moss', token: '--moss', hex: '#2E3B33', role: 'Dark sections and footer', note: 'Bone on moss 10.7:1', dark: true },
]

const support = [
  { name: 'Rule', hex: '#E3DDD2', role: 'Decorative dividers only' },
  { name: 'Field', hex: '#8C8478', role: 'Input borders, 3.4:1' },
  { name: 'Kiln hover', hex: '#934625', role: 'Primary button hover' },
  { name: 'Empty photo', hex: '#ECE6DC', role: 'Photo placeholder field' },
]

const statuses: { domain: string; items: [StatusTone, string][] }[] = [
  {
    domain: 'Booking',
    items: [
      ['pending', 'Awaiting reply'],
      ['ok', 'Confirmed'],
      ['active', 'In progress'],
      ['done', 'Completed'],
      ['stop', 'Declined'],
      ['stop', 'Expired'],
      ['stop', 'Cancelled'],
    ],
  },
  {
    domain: 'Sitter verification',
    items: [
      ['done', 'Not submitted'],
      ['pending', 'Under review'],
      ['ok', 'Verified'],
      ['stop', 'Verification failed'],
    ],
  },
  {
    domain: 'Payment',
    items: [
      ['pending', 'Processing'],
      ['ok', 'Paid'],
      ['stop', 'Payment failed'],
      ['refunded', 'Refunded'],
    ],
  },
]

const typeScale = [
  { cls: 't-display-xl', spec: 'Display XL, 52 to 128px', face: 'Zodiak 700, 0.92', sample: 'They’ll send you photos while you’re away.' },
  { cls: 't-display', spec: 'Display, 48 to 96px', face: 'Zodiak 600, 0.98', sample: 'How a stay works' },
  { cls: 't-h1', spec: 'H1, 36 to 60px', face: 'Zodiak 500, 1.05', sample: 'How we check every sitter' },
  { cls: 't-h2', spec: 'H2, 36 to 48px', face: 'Zodiak 500, 1.1', sample: 'Sitting for Pawfect' },
  { cls: 't-h3', spec: 'H3, 24px', face: 'Schibsted 600, 1.25', sample: 'Wing Chan, Tai Hang' },
  {
    cls: 't-lead',
    spec: 'Lead, 21px',
    face: 'Schibsted 400, 1.5',
    sample: 'Every sitter is ID- and background-checked before they appear in search. During a stay, they send photo and video updates in the app.',
  },
  {
    cls: 't-body',
    spec: 'Body, 18px (16px in the app)',
    face: 'Schibsted 400, 1.55',
    sample:
      'Messages stay inside Pawfect. Neither of you sees the other’s phone number or email, and chat opens only once a booking request has been sent.',
  },
  {
    cls: 't-small',
    spec: 'Small, 14px',
    face: 'Schibsted 400, 1.45',
    sample: 'Sitters have 24 hours to reply. If they don’t, the request expires and the dates stay open.',
  },
  { cls: 't-micro', spec: 'Micro, 12px', face: 'Schibsted 500, 1.4', sample: 'Sent at 2:32 pm' },
]

const spacing = [4, 8, 12, 16, 24, 32, 48, 64, 96, 128, 192]

const radii = [
  { name: 'Photo', value: 2, use: 'Photos read as prints' },
  { name: 'Control', value: 6, use: 'Buttons, inputs, chips' },
  { name: 'Card', value: 10, use: 'App cards and sheets' },
  { name: 'Bubble', value: 18, use: 'Chat only' },
]

function Section({ title, intro, children }: { title: string; intro?: string; children: ReactNode }) {
  return (
    <section className="border-t border-rule pt-12 pb-24 grid gap-10 lg:grid-cols-12 lg:gap-6">
      <header className="lg:col-span-3">
        <h2 className="t-h2">{title}</h2>
        {intro && <p className="t-small text-stone mt-4 max-w-[34ch]">{intro}</p>}
      </header>
      <div className="lg:col-span-9 min-w-0">{children}</div>
    </section>
  )
}

export default function Styleguide() {
  return (
    <div className="mx-auto max-w-[var(--page-max)] px-[var(--margin)]">
      <header className="flex items-baseline justify-between gap-6 py-6">
        <span className="font-display text-2xl font-semibold tracking-tight">Pawfect</span>
        <span className="t-small text-stone">Draft for approval, 11 October 2026</span>
      </header>

      <div className="pt-16 pb-24 lg:pt-24 lg:pb-32">
        <h1 className="t-display max-w-[12ch]">Style system</h1>
        <p className="t-lead text-stone mt-8">
          Tokens and components for the Pawfect site and app, drawn from the design brief. The landing page is built
          only after this is approved.
        </p>
      </div>

      <Section title="Color" intro="One warm base, one ink, one accent. Kiln marks the single primary action in a view and is never used for status.">
        <div className="grid grid-cols-2 md:grid-cols-3 gap-px bg-rule border border-rule">
          {core.map((c) => (
            <div
              key={c.token}
              className="flex min-h-48 flex-col justify-between p-5"
              style={{ background: c.hex, color: c.dark ? '#F7F4EF' : '#1C1A17' }}
            >
              <div>
                <p className="t-h3">{c.name}</p>
                <p className="t-small mt-1 opacity-80">{c.role}</p>
              </div>
              <div className="t-small">
                <p className="num">{c.hex}</p>
                <p className="opacity-80">{c.note}</p>
              </div>
            </div>
          ))}
        </div>

        <ul className="mt-8 grid grid-cols-2 md:grid-cols-4 gap-6">
          {support.map((s) => (
            <li key={s.name} className="flex items-center gap-3">
              <span className="size-10 shrink-0 rounded-control border border-rule" style={{ background: s.hex }} />
              <span className="t-small">
                <span className="block font-semibold">{s.name}</span>
                <span className="block text-stone num">{s.hex}</span>
                <span className="block text-stone">{s.role}</span>
              </span>
            </li>
          ))}
        </ul>

        <div className="mt-16 grid gap-8">
          <p className="t-small text-stone max-w-[60ch]">
            Status always pairs an icon with a word. Names follow the report’s booking, verification and payment states;
            the final list comes from the Java enums.
          </p>
          {statuses.map((group) => (
            <div key={group.domain} className="grid gap-3 md:grid-cols-[180px_1fr] md:items-baseline">
              <h3 className="t-small font-semibold">{group.domain}</h3>
              <div className="flex flex-wrap gap-2">
                {group.items.map(([tone, label]) => (
                  <StatusChip key={label} tone={tone}>
                    {label}
                  </StatusChip>
                ))}
              </div>
            </div>
          ))}
        </div>
      </Section>

      <Section title="Type" intro="Zodiak for display, Schibsted Grotesk for everything a person reads or types. Left-aligned, ragged right, sentence case.">
        <div className="grid">
          {typeScale.map((t) => (
            <div key={t.cls} className="grid gap-3 border-b border-rule py-8 first:pt-0 md:grid-cols-[200px_1fr] md:gap-6">
              <div className="t-small text-stone">
                <p className="text-ink font-semibold">{t.spec}</p>
                <p>{t.face}</p>
              </div>
              <p className={t.cls}>{t.sample}</p>
            </div>
          ))}
          <div className="grid gap-3 py-8 md:grid-cols-[200px_1fr] md:gap-6">
            <div className="t-small text-stone">
              <p className="text-ink font-semibold">Figures</p>
              <p>Tabular, for prices, dates and tables</p>
            </div>
            <table className="t-body-app num w-full max-w-md border-collapse">
              <tbody>
                {[
                  ['3 nights, Wing Chan', 'HK$ 660.00'],
                  ['Service fee', 'HK$ 79.20'],
                  ['Total', 'HK$ 739.20'],
                ].map(([label, amount], i, rows) => (
                  <tr key={label} className={i === rows.length - 1 ? 'font-semibold border-t border-ink' : 'border-b border-rule'}>
                    <td className="py-2">{label}</td>
                    <td className="py-2 text-right">{amount}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </Section>

      <Section title="Space and shape" intro="A 4px base. Landing sections sit 192px apart, 96px on phones. Radius tells you what something is.">
        <ul className="grid gap-2">
          {spacing.map((s, i) => (
            <li key={s} className="grid grid-cols-[72px_1fr] items-center gap-4 t-small num">
              <span className="text-stone">
                s-{i + 1}, {s}px
              </span>
              <span className="h-3 bg-moss" style={{ width: s }} />
            </li>
          ))}
        </ul>

        <div className="mt-16 grid grid-cols-2 md:grid-cols-4 gap-6">
          {radii.map((r) => (
            <div key={r.name}>
              <div className="h-28 border border-ink bg-paper" style={{ borderRadius: r.value }} />
              <p className="t-small mt-3 font-semibold">
                {r.name}, {r.value}px
              </p>
              <p className="t-small text-stone">{r.use}</p>
            </div>
          ))}
        </div>
      </Section>

      <Section title="Controls" intro="One primary button per view. A second action is a quiet button or a text link, never another bright fill.">
        <div className="grid gap-12">
          <div className="flex flex-wrap items-center gap-6">
            <Button>Find a sitter</Button>
            <Button variant="quiet">View profile</Button>
            <a href="#controls" className="link">
              Become a sitter
            </a>
            <Button disabled>Send request</Button>
          </div>

          <div className="grid gap-6 md:grid-cols-2">
            <div className="flex items-center gap-6">
              <Loader variant="inline" label="Finding sitters near you" />
              <p className="t-small text-stone">Loading on bone, in kiln</p>
            </div>
            <div className="moss-band flex items-center gap-6 rounded-card p-6">
              <Loader variant="inline" />
              <p className="t-small">On moss, the paws switch to bone</p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-6 rounded-card bg-moss p-8 text-bone">
            <p className="t-body max-w-[36ch]">On moss, the action uses a bone fill so it never becomes a second kiln button.</p>
            <Button variant="inverse">Apply to sit</Button>
          </div>

          <nav aria-label="Example navigation" className="flex flex-wrap gap-8 t-small">
            <a href="#nav" className="link link-nav" aria-current="page">
              Find a sitter
            </a>
            <a href="#nav" className="link link-nav">
              Become a sitter
            </a>
            <a href="#nav" className="link link-nav">
              Log in
            </a>
          </nav>

          <p className="t-body">
            Links inside running text stay underlined, like{' '}
            <a href="#controls" className="link-inline">
              how verification works
            </a>
            , so they never rely on color alone.
          </p>

          <div className="grid gap-8 md:grid-cols-2">
            <Field label="District" hint="We show sitters who cover this area." placeholder="Tai Hang" />
            <Field label="Start date" type="text" defaultValue="3 Oct 2026" error="Pick a start date on or after today." />
          </div>
        </div>
      </Section>

      <Section title="Photos and profiles" intro="Profile photos come only from users’ own uploads. Fixed crops and a faint inner rule keep uneven uploads looking like a set; until one is added, a flat field shows the initial.">
        <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
          <article className="rounded-card border border-rule bg-paper p-4">
            <Photo ratio="4/5" alt="Daniel Ho's profile photo" initial="D" />
            <div className="mt-4 grid justify-items-start gap-1">
              <h3 className="t-h3">Daniel Ho</h3>
              <VerifiedMark />
              <p className="t-small text-stone mt-2">HK$ 220 a night, within 5 km of Tai Hang</p>
              <p className="t-small text-stone">Dogs, cats. Gives injections.</p>
              <p className="t-small mt-2">4.9 from 27 stays</p>
            </div>
          </article>

          <article className="rounded-card border border-rule bg-paper p-4">
            <Photo ratio="4/5" alt="Wing Chan has not added a photo yet" initial="W" />
            <div className="mt-4 grid justify-items-start gap-1">
              <h3 className="t-h3">Wing Chan</h3>
              <StatusChip tone="pending">Under review</StatusChip>
              <p className="t-small text-stone mt-2">HK$ 180 a night, within 3 km of Sai Ying Pun</p>
              <p className="t-small text-stone">Cats, birds.</p>
              <p className="t-small text-stone mt-2">New on Pawfect. Ratings show after 3 stays.</p>
            </div>
          </article>

          <div className="grid content-start gap-3">
            <Photo ratio="1/1" alt="Mochi's pet photo" initial="M" />
            <p className="t-small">
              <span className="font-semibold">Mochi</span>
              <span className="text-stone"> pet photos crop to a square</span>
            </p>
          </div>
        </div>
      </Section>

      <Section title="Messages" intro="Chat is scoped to one booking. Updates arrive inline; the bubble is the only soft shape in the system.">
        <div className="max-w-[400px] rounded-card border border-rule bg-bone p-4 grid gap-3">
          <p className="chat-system">
            <StatusChip tone="ok">Confirmed</StatusChip>
            <span>14 to 17 November</span>
          </p>
          <p className="chat-system">
            <StatusChip tone="active">In progress</StatusChip>
            <span>Wing checked in at 9:05 am</span>
          </p>
          <div className="bubble bubble-photo">
            <Photo name="sitter-sofa" widths={[640, 678]} ratio="3/2" alt="A dog and a cat being stroked on the sofa" sizes="360px" />
            <p className="bubble-caption">Both fed. Mochi is pretending not to like the new bed.</p>
          </div>
          <p className="t-micro text-stone">Sent at 2:32 pm</p>
          <p className="bubble bubble-own">Thank you! Did Bao go for his walk?</p>
        </div>
      </Section>

      <footer className="border-t border-rule py-12 t-small text-stone grid gap-2 [&>p]:max-w-[70ch]">
        <p>
          Photos are graded at build time with <code>npm run photos</code>. pic 4.jpg is excluded because it carries a
          stock watermark.
        </p>
        <p>The source photos are 550 to 1200px wide; production needs higher-resolution, licensed originals.</p>
      </footer>
    </div>
  )
}
