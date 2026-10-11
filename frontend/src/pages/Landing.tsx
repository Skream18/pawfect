import { useRef } from 'react'
import { useLandingMotion } from '../motion/useLandingMotion'
import { Checks } from './landing/Checks'
import { ForSitters } from './landing/ForSitters'
import { Hero } from './landing/Hero'
import { SiteFooter } from './landing/SiteFooter'
import { SiteHeader } from './landing/SiteHeader'
import { StayStory } from './landing/StayStory'

export default function Landing() {
  const root = useRef<HTMLDivElement>(null)
  useLandingMotion(root)

  return (
    <div ref={root}>
      <a href="#main" className="skip-link">
        Skip to content
      </a>
      <SiteHeader />
      <main id="main">
        <Hero />
        <Checks />
        <StayStory />
        <ForSitters />
      </main>
      <SiteFooter />
    </div>
  )
}
