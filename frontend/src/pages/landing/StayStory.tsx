import { useLayoutEffect, useRef, useState, type ReactNode } from 'react'
import { Photo } from '../../components/Photo'
import { StatusChip } from '../../components/StatusChip'
import { MOTION_OK, ScrollTrigger, scrollToY } from '../../motion/motion'
import { useMediaQuery } from '../../motion/useMediaQuery'

const steps = [
  {
    title: 'Request sent',
    body: 'Choose dates, tell the sitter about your pet and send a request. Chat opens now. The sitter has 24 hours to accept; if they don’t, the request expires and you can ask someone else.',
  },
  {
    title: 'Confirmed',
    body: 'Once the sitter accepts, the dates come off their calendar so nobody else can book them. Pay by card or WeChat Pay.',
  },
  {
    title: 'Checked in',
    body: 'The sitter checks in when the stay starts. From then on they can send photos and short videos in the chat.',
  },
  {
    title: 'Completed',
    body: 'When the stay ends, rate it and leave a review. Only owners who completed a booking can review a sitter.',
  },
]

const messages: { step: number; key: string; node: ReactNode }[] = [
  {
    step: 0,
    key: 'request',
    node: (
      <p className="bubble bubble-own">
        Hi Wing. Bao pulls on the lead and Mochi needs ear drops at night. Are 14 to 17 November okay?
      </p>
    ),
  },
  {
    step: 0,
    key: 'awaiting',
    node: (
      <p className="chat-system">
        <StatusChip tone="pending">Awaiting reply</StatusChip>
        <span>Wing has until 8:12 pm tomorrow</span>
      </p>
    ),
  },
  {
    step: 1,
    key: 'reply',
    node: <p className="bubble">Happy to. I’ve given my own cat ear drops for years.</p>,
  },
  {
    step: 1,
    key: 'confirmed',
    node: (
      <p className="chat-system">
        <StatusChip tone="ok">Confirmed</StatusChip>
        <span>14 to 17 November, paid by card</span>
      </p>
    ),
  },
  {
    step: 2,
    key: 'checkin',
    node: (
      <p className="chat-system">
        <StatusChip tone="active">In progress</StatusChip>
        <span>Wing checked in at 9:05 am</span>
      </p>
    ),
  },
  {
    step: 2,
    key: 'photo',
    node: (
      <div className="bubble bubble-photo">
        <Photo name="sitter-sofa" widths={[640, 678]} ratio="3/2" sizes="320px" alt="A dog and a cat being stroked on the sofa" />
        <p className="bubble-caption">Both fed. Mochi is pretending not to like the new bed.</p>
      </div>
    ),
  },
  {
    step: 2,
    key: 'video',
    node: (
      <div className="bubble bubble-photo">
        <div className="video-still">
          <Photo name="lap-cat-dog" widths={[547]} ratio="3/2" sizes="320px" alt="Video still: a cat and a dog resting beside someone on the sofa" />
          <span className="video-badge t-micro">Video, 0:12</span>
        </div>
      </div>
    ),
  },
  {
    step: 3,
    key: 'done',
    node: (
      <p className="chat-system">
        <StatusChip tone="done">Completed</StatusChip>
        <span>Stay ended 17 November</span>
      </p>
    ),
  },
  {
    step: 3,
    key: 'review',
    node: (
      <div className="review-prompt">
        <p className="t-small font-semibold">How was the stay with Wing?</p>
        <p className="stars" aria-hidden="true">
          {'★★★★★'}
        </p>
        <p className="t-small text-stone">Rate it from 1 to 5 and add a comment if you like.</p>
      </div>
    ),
  },
]

function Thread({ step }: { step: number }) {
  return (
    <div data-reveal-item className="thread" aria-label="Example booking chat">
      <div className="thread-head">
        <p className="t-small font-semibold">Wing Chan</p>
        <p className="t-small text-stone">Bao and Mochi, 14 to 17 November</p>
      </div>
      <div className="thread-body">
        {messages
          .filter((m) => m.step <= step)
          .map((m) => (
            <div key={m.key} className="thread-msg">
              {m.node}
            </div>
          ))}
      </div>
    </div>
  )
}

export function StayStory() {
  const pinned = useMediaQuery(`(min-width: 1024px) and ${MOTION_OK}`)
  const section = useRef<HTMLElement>(null)
  const [step, setStep] = useState(0)

  useLayoutEffect(() => {
    const el = section.current
    if (!pinned || !el) return
    const st = ScrollTrigger.create({
      trigger: el,
      start: 'top top',
      end: 'bottom bottom',
      onUpdate: (self) => {
        const position = self.progress * steps.length
        const current = Math.min(steps.length - 1, Math.floor(position))
        el.style.setProperty('--stage-progress', String(Math.min(1, position - current)))
        setStep(current)
      },
    })
    return () => {
      st.kill()
      el.style.removeProperty('--stage-progress')
    }
  }, [pinned])

  const goTo = (i: number) => {
    const el = section.current
    if (!el) return
    const travel = el.offsetHeight - window.innerHeight
    scrollToY(el.offsetTop + travel * ((i + 0.5) / steps.length))
  }

  const shown = pinned ? step : steps.length - 1

  return (
    <section ref={section} aria-labelledby="stay-title" className={`section stay ${pinned ? 'stay-pinned' : ''}`}>
      <div className="stay-frame">
        <div data-reveal className="wrap stay-grid">
          <div className="stay-copy">
            <h2 id="stay-title" data-reveal-item className="t-h1 stay-title">
              How a stay works
            </h2>
            <ol data-reveal-item className="steps">
              {steps.map((s, i) => (
                <li key={s.title} className="step" data-active={pinned ? i === step : true}>
                  <button
                    type="button"
                    className="step-head"
                    onClick={() => goTo(i)}
                    disabled={!pinned}
                    aria-current={pinned && i === step ? 'step' : undefined}
                  >
                    <span className="step-num num">{i + 1}</span>
                    <span className="t-h3">{s.title}</span>
                  </button>
                  <div className="step-body">
                    <p className="t-body text-stone">{s.body}</p>
                  </div>
                </li>
              ))}
            </ol>
          </div>
          <Thread step={shown} />
        </div>
      </div>
    </section>
  )
}
