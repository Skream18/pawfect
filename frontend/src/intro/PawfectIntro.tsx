import gsap from 'gsap'
import { useLayoutEffect, useRef, useState } from 'react'
import { setScrollLocked } from '../motion/motion'
import { finishIntro } from './introGate'
import './intro.css'

const MOTION_OK = '(prefers-reduced-motion: no-preference)'
const MIN_MS = 1800
const MAX_MS = 8000
const CLIP_ID = 'pawfect-intro-clip'

/** Resolves a share of the bar as each real thing finishes loading: fonts, the window, and priority images. */
function trackLoading() {
  const tasks: Promise<unknown>[] = [
    document.fonts.ready,
    new Promise<void>((resolve) => {
      if (document.readyState === 'complete') resolve()
      else window.addEventListener('load', () => resolve(), { once: true })
    }),
  ]
  document.querySelectorAll<HTMLImageElement>('img[fetchpriority="high"]').forEach((img) => {
    if (img.complete) return
    tasks.push(
      new Promise<void>((resolve) => {
        img.addEventListener('load', () => resolve(), { once: true })
        img.addEventListener('error', () => resolve(), { once: true })
      }),
    )
  })

  const state = { real: 0 }
  let settled = 0
  tasks.forEach((task) => task.finally(() => (state.real = ++settled / tasks.length)))
  return state
}

/**
 * The top and bottom of the inked letters relative to the baseline. The SVG text box includes the font's
 * descender space, which "Pawfect" never uses, so the fill would spend its first fifth rising through nothing.
 */
function inkHeight(size: number) {
  const canvas = document.createElement('canvas')
  canvas.width = size * 6
  canvas.height = size * 2
  const g = canvas.getContext('2d', { willReadFrequently: true })!
  const baseline = size * 1.4
  g.font = `600 ${size}px Zodiak`
  g.fillText('Pawfect', size * 0.5, baseline)
  const { data, width, height } = g.getImageData(0, 0, canvas.width, canvas.height)
  let top = height
  let bottom = 0
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      if (data[(y * width + x) * 4 + 3] > 0) {
        top = Math.min(top, y)
        bottom = y
        break
      }
    }
  }
  return { top: top - baseline, bottom: bottom + 1 - baseline }
}

/** Sizes the SVG to the inked Zodiak letters and draws a wave long enough to drift one wavelength. */
function layout(svg: SVGSVGElement, wave: SVGPathElement) {
  const box = svg.querySelector<SVGTextElement>('.intro-word-base')!.getBBox()
  const ink = inkHeight(200)
  const inkSize = ink.bottom - ink.top
  svg.setAttribute('viewBox', `${box.x} ${ink.top} ${box.width} ${inkSize}`)

  const amp = inkSize * 0.1
  const len = box.width / 3.4
  let d = `M ${-len} 0`
  for (let x = -len; x < box.width + len; x += len) d += ` q ${len / 4} ${-amp} ${len / 2} 0 t ${len / 2} 0`
  d += ` V ${inkSize + amp * 4} H ${-len} Z`
  wave.setAttribute('d', d)

  return { left: box.x, empty: ink.bottom + amp, full: ink.top - amp, wavelength: len }
}

export function PawfectIntro() {
  const [finished, setFinished] = useState(false)
  const root = useRef<HTMLDivElement>(null)
  const stage = useRef<HTMLDivElement>(null)
  const svg = useRef<SVGSVGElement>(null)
  const rise = useRef<SVGGElement>(null)
  const drift = useRef<SVGGElement>(null)
  const wave = useRef<SVGPathElement>(null)
  const counter = useRef<HTMLSpanElement>(null)

  useLayoutEffect(() => {
    setScrollLocked(true)
    const motionOk = window.matchMedia(MOTION_OK).matches
    const loading = trackLoading()
    const start = performance.now()
    const ctx = gsap.context(() => {}, root)
    let tick: (() => void) | null = null
    let cancelled = false

    const show = (p: number, geo: ReturnType<typeof layout>) => {
      gsap.set(rise.current, { y: geo.empty + (geo.full - geo.empty) * p })
      const pct = Math.round(p * 100)
      counter.current!.textContent = `Loading… ${pct}%`
      root.current!.setAttribute('aria-valuenow', String(pct))
    }

    const reveal = () =>
      ctx.add(() => {
        const tl = gsap.timeline({
          onComplete: () => {
            setScrollLocked(false)
            setFinished(true)
          },
        })
        tl.to(counter.current, { opacity: 0, duration: 0.2 })
        if (motionOk) {
          tl.to(stage.current, { scale: 4.5, filter: 'blur(18px)', opacity: 0, duration: 1.1, ease: 'power2.in' }, '+=0.35')
            .add(() => {
              root.current!.style.pointerEvents = 'none'
              finishIntro()
            }, '-=0.6')
            .to('.intro-backdrop', { opacity: 0, duration: 0.6, ease: 'power1.out' }, '<')
        } else {
          tl.add(() => {
            root.current!.style.pointerEvents = 'none'
            finishIntro()
          }).to([stage.current, '.intro-backdrop'], { opacity: 0, duration: 0.28 }, '+=0.3')
        }
      })

    document.fonts.load('600 200px Zodiak').then(() => {
      if (cancelled) return
      const geo = layout(svg.current!, wave.current!)
      gsap.set(drift.current, { x: geo.left })
      gsap.set(stage.current, { visibility: 'visible' })

      if (!motionOk) {
        show(1, geo)
        counter.current!.style.opacity = '0'
        tick = () => {
          if (loading.real < 1 && performance.now() - start < MAX_MS) return
          gsap.ticker.remove(tick!)
          reveal()
        }
        gsap.ticker.add(tick)
        return
      }

      ctx.add(() => {
        gsap.to(drift.current, { x: geo.left - geo.wavelength, duration: 1.4, ease: 'none', repeat: -1 })
      })
      const shown = { p: 0 }
      show(0, geo)
      tick = () => {
        const elapsed = performance.now() - start
        const target = elapsed >= MAX_MS ? 1 : Math.min(elapsed / MIN_MS, loading.real, 1)
        shown.p += (target - shown.p) * 0.12
        if (target === 1 && shown.p > 0.995) shown.p = 1
        show(shown.p, geo)
        if (shown.p === 1) {
          gsap.ticker.remove(tick!)
          reveal()
        }
      }
      gsap.ticker.add(tick)
    })

    return () => {
      cancelled = true
      if (tick) gsap.ticker.remove(tick)
      ctx.revert()
      setScrollLocked(false)
    }
  }, [])

  if (finished) return null

  return (
    <div
      ref={root}
      className="intro"
      role="progressbar"
      aria-label="Loading Pawfect"
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={0}
    >
      <div className="intro-backdrop" />
      <div ref={stage} className="intro-stage" aria-hidden="true">
        <svg ref={svg} className="intro-word" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <clipPath id={CLIP_ID}>
              <text x="0" y="0">Pawfect</text>
            </clipPath>
          </defs>
          <text className="intro-word-base" x="0" y="0">
            Pawfect
          </text>
          <g clipPath={`url(#${CLIP_ID})`}>
            <g ref={rise}>
              <g ref={drift}>
                <path ref={wave} className="intro-wave" />
              </g>
            </g>
          </g>
        </svg>
        <span ref={counter} className="intro-counter">
          Loading… 0%
        </span>
      </div>
    </div>
  )
}
