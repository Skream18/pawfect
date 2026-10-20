import { useLayoutEffect, useRef, useState } from 'react'
import { Photo } from '../../components/Photo'
import { MOTION_OK, ScrollTrigger, scrollToY } from '../../motion/motion'
import { useMediaQuery } from '../../motion/useMediaQuery'

const checks = [
  {
    title: 'Photo ID and proof of address',
    body: 'Every sitter uploads both. A Pawfect admin reviews them by hand.',
  },
  {
    title: 'A background check',
    body: 'Run before a sitter is approved, either by our team or through a background-check provider.',
  },
  {
    title: 'Approved sitters only',
    body: 'Profiles stay out of search until every check is done. Approved sitters carry a Verified mark.',
  },
  {
    title: 'Reviews from real stays',
    body: 'Only owners with a completed booking can review a sitter. A sitter’s average rating appears once they have three reviews.',
  },
]

/**
 * On desktop the section pins (like StayStory): the heading and photo hold still while scrolling slides the
 * four checks in from the right, one at a time. Once all four are in, it unpins for good, so there's no extra
 * scroll on the way down or hold on the way back up. Phones and reduced motion get a plain stack.
 */
export function Checks() {
  const canPin = useMediaQuery(`(min-width: 1024px) and ${MOTION_OK}`)
  const section = useRef<HTMLElement>(null)
  const grid = useRef<HTMLDivElement>(null)
  const aside = useRef<HTMLDivElement>(null)
  // How many checks have slid in. Only ever grows, so a check never slides back out.
  const [shown, setShown] = useState(0)
  // One-time flag: set when the last check is in. The section never pins again on this visit.
  const [done, setDone] = useState(false)
  // Where the content sat on screen just before unpinning, to keep it there afterwards.
  const heldAt = useRef<number | null>(null)
  const pinned = canPin && !done

  useLayoutEffect(() => {
    const el = section.current
    if (!pinned || !el) return
    const update = (progress: number) => {
      // One slice of scroll before the first check, then one per check.
      const reached = Math.min(checks.length, Math.floor(progress * (checks.length + 1)))
      setShown((n) => Math.max(n, reached))
      if (reached === checks.length && heldAt.current === null) {
        heldAt.current = grid.current?.getBoundingClientRect().top ?? 0
        setDone(true)
      }
    }
    const st = ScrollTrigger.create({
      trigger: el,
      start: 'top top',
      end: 'bottom bottom',
      onUpdate: (self) => update(self.progress),
    })
    // Arriving already part-way through (a reload, an anchor link) shows what's been passed.
    update(st.progress)
    return () => st.kill()
  }, [pinned])

  // Before the first check, the heading and photo sit in the middle of the page. Measure how far that is from
  // their place in the left column (offsets ignore transforms, so the slide itself doesn't skew it).
  useLayoutEffect(() => {
    const g = grid.current
    const a = aside.current
    if (!pinned || !g || !a) return
    const measure = () => {
      const shift = g.offsetLeft + g.offsetWidth / 2 - (a.offsetLeft + a.offsetWidth / 2)
      a.style.setProperty('--aside-shift', `${shift}px`)
    }
    measure()
    const observer = new ResizeObserver(measure)
    observer.observe(g)
    return () => observer.disconnect()
  }, [pinned])

  // Unpinning drops the section to its natural height. Shift the scroll by the same amount in the same frame,
  // so nothing on screen moves, then let the triggers further down measure the new layout.
  useLayoutEffect(() => {
    if (!done || heldAt.current === null || !grid.current) return
    scrollToY(window.scrollY + grid.current.getBoundingClientRect().top - heldAt.current, { immediate: true })
    ScrollTrigger.refresh()
  }, [done])

  return (
    <section
      ref={section}
      id="checks"
      aria-labelledby="checks-title"
      className={`section checks ${pinned ? 'checks-pinned' : ''}`}
    >
      <div className="checks-frame">
        <div ref={grid} data-reveal className="wrap checks-grid">
          <div ref={aside} className="checks-aside" data-centred={pinned && shown === 0}>
            <h2 id="checks-title" data-reveal-item className="t-h1 checks-title">
              How we check every sitter
            </h2>
            <div data-reveal-item className="checks-photo">
              <Photo
                name="hand-and-cat"
                widths={[640, 1200]}
                ratio="16/9"
                sizes="(min-width: 1024px) 40vw, 100vw"
                alt="A ginger cat leaning into a hand, eyes closed"
              />
            </div>
          </div>
          <ul className="checks-list">
            {checks.map((c, i) => (
              <li
                key={c.title}
                // On desktop the scroll position reveals each check; otherwise the usual reveal on entry.
                {...(canPin ? { 'data-shown': i < shown } : { 'data-reveal-item': '' })}
              >
                <h3 className="t-h3">{c.title}</h3>
                <p className="t-body text-stone">{c.body}</p>
              </li>
            ))}
          </ul>
        </div>
      </div>
    </section>
  )
}
