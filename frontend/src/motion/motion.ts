import gsap from 'gsap'
import { CustomEase } from 'gsap/CustomEase'
import { ScrollTrigger } from 'gsap/ScrollTrigger'
import Lenis from 'lenis'
import 'lenis/dist/lenis.css'

gsap.registerPlugin(ScrollTrigger, CustomEase)

export { gsap, ScrollTrigger }

export const MOTION_OK = '(prefers-reduced-motion: no-preference)'

let lenis: Lenis | null = null
let scrollLocked = false

/** Holds the page still, e.g. while a full-screen overlay is up. */
export function setScrollLocked(locked: boolean) {
  scrollLocked = locked
  document.documentElement.classList.toggle('scroll-locked', locked)
  if (locked) lenis?.stop()
  else lenis?.start()
}

export function startSmoothScroll() {
  if (!window.matchMedia(MOTION_OK).matches) return () => {}

  lenis = new Lenis({ anchors: true })
  if (scrollLocked) lenis.stop()
  lenis.on('scroll', ScrollTrigger.update)
  const tick = (time: number) => lenis?.raf(time * 1000)
  gsap.ticker.add(tick)
  gsap.ticker.lagSmoothing(0)

  return () => {
    gsap.ticker.remove(tick)
    lenis?.destroy()
    lenis = null
  }
}

export function scrollToY(top: number) {
  if (lenis) lenis.scrollTo(top)
  else window.scrollTo({ top })
}

// The reveal pattern is defined once, from --dur-slow and --ease-out in tokens.css.
export function readRevealTokens() {
  const root = getComputedStyle(document.documentElement)
  const duration = parseFloat(root.getPropertyValue('--dur-slow')) / 1000
  const [x1, y1, x2, y2] = (root.getPropertyValue('--ease-out').match(/-?[\d.]+/g) ?? ['0.2', '0.7', '0.1', '1']).map(Number)
  const ease = CustomEase.create('pawfect-out', `M0,0 C${x1},${y1} ${x2},${y2} 1,1`)

  return { duration, ease, y: 16, stagger: 0.08, start: 'top 85%' }
}
