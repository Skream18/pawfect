import { useEffect, useRef } from 'react'
import { useLocation } from 'react-router-dom'

/*
 * Cat paw prints that follow the mouse, after clement87/cat-paw-prints (MIT): a four-step gait (front-left,
 * back-right, front-right, back-left), each print turned the way the pointer is moving.
 * Change the feel here.
 */
const PAW_TRAIL = {
  color: '#ff8800',
  /** Prints on screen at once; the oldest goes first. */
  maxPaws: 4,
  /** How long a print takes to fade out. */
  fadeMs: 4800,
  /** How far the pointer moves before the next print. */
  spawnDistancePx: 20,
  /** Minimum time between prints. */
  spawnIntervalMs: 15,
  sizePx: 30,
  /** Starting opacity of a print on the landing page, and on every other page (owner, sitter, admin). */
  opacity: { landing: 0.8, elsewhere: 0.15 },
}

// Where each step of the gait lands, relative to the pointer: sideways (- left, + right) and how far behind.
const GAIT = [
  { side: -1, behind: 5 }, // front left
  { side: 1, behind: 55 }, // back right
  { side: 1, behind: 5 }, // front right
  { side: -1, behind: 55 }, // back left
]
const SIDE_OFFSET = 16

// A pad and four toes, toes pointing up (the direction of travel once rotated).
const PAW_SVG = `<svg viewBox="0 0 24 24" width="100%" height="100%" aria-hidden="true"><ellipse cx="12" cy="16.5" rx="5.2" ry="4.4"/><ellipse cx="5.6" cy="10.4" rx="1.9" ry="2.4" transform="rotate(-20 5.6 10.4)"/><ellipse cx="9.6" cy="6.4" rx="2" ry="2.6" transform="rotate(-6 9.6 6.4)"/><ellipse cx="14.4" cy="6.4" rx="2" ry="2.6" transform="rotate(6 14.4 6.4)"/><ellipse cx="18.4" cy="10.4" rx="1.9" ry="2.4" transform="rotate(20 18.4 10.4)"/></svg>`

/**
 * Mounted once for the whole site (inside the router). Full strength on the landing page, faint in the app.
 * Mouse only, and off for people who've asked for reduced motion.
 */
export function PawTrail() {
  const { pathname } = useLocation()
  const layerRef = useRef<HTMLDivElement | null>(null)

  useEffect(() => {
    const opacity = pathname === '/' ? PAW_TRAIL.opacity.landing : PAW_TRAIL.opacity.elsewhere
    layerRef.current?.style.setProperty('--paw-opacity', String(opacity))
  }, [pathname])

  useEffect(() => {
    const motionOk = window.matchMedia('(prefers-reduced-motion: no-preference)')
    const layer = document.createElement('div')
    layer.className = 'paw-trail'
    layer.setAttribute('aria-hidden', 'true')
    layer.style.setProperty('--paw-color', PAW_TRAIL.color)
    layer.style.setProperty('--paw-size', `${PAW_TRAIL.sizePx}px`)
    layer.style.setProperty('--paw-fade', `${PAW_TRAIL.fadeMs}ms`)
    layer.style.setProperty('--paw-opacity', String(window.location.pathname === '/' ? PAW_TRAIL.opacity.landing : PAW_TRAIL.opacity.elsewhere))
    document.body.appendChild(layer)
    layerRef.current = layer

    let last: { x: number; y: number; at: number } | null = null
    let step = 0

    const onMove = (e: PointerEvent) => {
      if (e.pointerType !== 'mouse' || !motionOk.matches) return
      const now = performance.now()
      if (!last) {
        last = { x: e.clientX, y: e.clientY, at: now }
        return
      }
      const dx = e.clientX - last.x
      const dy = e.clientY - last.y
      const distance = Math.hypot(dx, dy)
      if (distance < PAW_TRAIL.spawnDistancePx || now - last.at < PAW_TRAIL.spawnIntervalMs) return

      // Unit vectors along the movement and to its right, to place the print within the gait.
      const ux = dx / distance
      const uy = dy / distance
      const { side, behind } = GAIT[step++ % GAIT.length]
      const jitter = () => (Math.random() - 0.5) * 8
      const x = e.clientX - ux * (behind + jitter()) - uy * side * (SIDE_OFFSET + jitter())
      const y = e.clientY - uy * (behind + jitter()) + ux * side * (SIDE_OFFSET + jitter())
      const angle = (Math.atan2(dy, dx) * 180) / Math.PI + 90

      const paw = document.createElement('span')
      paw.className = 'paw-print'
      paw.innerHTML = PAW_SVG
      paw.style.left = `${x}px`
      paw.style.top = `${y}px`
      paw.style.transform = `translate(-50%, -50%) rotate(${angle}deg) scaleX(${side})`
      paw.addEventListener('animationend', () => paw.remove(), { once: true })
      layer.appendChild(paw)
      while (layer.childElementCount > PAW_TRAIL.maxPaws) layer.firstElementChild?.remove()

      last = { x: e.clientX, y: e.clientY, at: now }
    }

    // A fresh trail after the pointer leaves the window, rather than a long jump from where it left.
    const onLeave = () => {
      last = null
    }

    window.addEventListener('pointermove', onMove, { passive: true })
    document.documentElement.addEventListener('pointerleave', onLeave)
    return () => {
      window.removeEventListener('pointermove', onMove)
      document.documentElement.removeEventListener('pointerleave', onLeave)
      layer.remove()
    }
  }, [])

  return null
}
