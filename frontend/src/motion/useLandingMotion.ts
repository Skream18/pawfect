import { useLayoutEffect, type RefObject } from 'react'
import { MOTION_OK, gsap, readRevealTokens, startSmoothScroll } from './motion'

export function useLandingMotion(root: RefObject<HTMLElement | null>) {
  useLayoutEffect(() => {
    const stopScroll = startSmoothScroll()
    const mm = gsap.matchMedia(root.current ?? undefined)

    mm.add(MOTION_OK, () => {
      const reveal = readRevealTokens()

      gsap.utils.toArray<HTMLElement>('[data-reveal]').forEach((group) => {
        const items = group.querySelectorAll('[data-reveal-item]')
        const onLoad = group.dataset.reveal === 'load'

        gsap.from(items, {
          opacity: 0,
          y: reveal.y,
          duration: reveal.duration,
          ease: reveal.ease,
          stagger: reveal.stagger,
          delay: onLoad ? 0.1 : 0,
          scrollTrigger: onLoad ? undefined : { trigger: group, start: reveal.start, once: true },
        })
      })

      gsap.utils.toArray<HTMLElement>('[data-scale-photo]').forEach((frame) => {
        gsap.fromTo(
          frame.querySelector('img'),
          { scale: 1.08 },
          { scale: 1, ease: 'none', scrollTrigger: { trigger: frame, start: 'top bottom', end: 'bottom top', scrub: true } },
        )
      })
    })

    return () => {
      mm.revert()
      stopScroll()
    }
  }, [root])
}
