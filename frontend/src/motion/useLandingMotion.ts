import { useLayoutEffect, type RefObject } from 'react'
import { introDone } from '../intro/introGate'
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

        // data-reveal-y overrides the travel, e.g. the hero rising from well below.
        const y = group.dataset.revealY ? Number(group.dataset.revealY) : reveal.y

        const tween = gsap.from(items, {
          opacity: 0,
          y,
          duration: onLoad ? reveal.duration * 1.6 : reveal.duration,
          ease: reveal.ease,
          stagger: reveal.stagger,
          paused: onLoad,
          scrollTrigger: onLoad ? undefined : { trigger: group, start: reveal.start, once: true },
        })
        // The hero rises in as the loading screen clears, not unseen underneath it.
        if (onLoad) introDone.then(() => tween.play())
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
