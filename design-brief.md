# Pawfect — Design Brief

Oct 11, 2026 · @Shahmeer Khan KHANZADA

## Positioning

Pawfect should read as a trusted, editorial pet-care brand — closer to a boutique hospitality site than an app-store listing. The current "Vibe coded pawfect theme" (gradient-blob hero, cartoon dog-and-cat mascot, pill badge, orange/yellow CTA pair) is the exact look to move away from: it's instantly recognizable as a templated AI build, and it undersells a product with real verification, scheduling, and payment infrastructure behind it.

Target feel: confident, warm, a little restrained — real photography and real typography doing the work, not illustration and gradients. [landonorris.com](https://landonorris.com/) and [metic.studio/ena](https://metic.studio/ena) are the reference points for *how it moves and reads* (bold editorial type, generous whitespace, scroll-driven reveals); Rover is the reference for *what works functionally* (search-first hero, clear service breakdown) — but executed in Pawfect's own, more premium visual language.

## What to avoid

Specific anti-patterns from the current theme, and why each reads as "vibe coded":

- **Cartoon/illustrated mascots** (the smiling dog-and-cat pair) — generic stock-illustration style used by hundreds of AI-generated SaaS landing pages. Replace with real photography.
- **Gradient-blob backgrounds** (soft orange/peach wave shapes behind the hero) — a default output pattern from page-builder AI tools. Use flat, considered color fields or full-bleed photography instead.
- **Rounded "pill" badges** ("#1 Pet Care Platform in Hong Kong") — an unverifiable claim in a template component. Drop it, or replace with a real, specific proof point (review count, number of verified sitters).
- **Script/display logotype paired with a heavy sans headline** — a common but mismatched template pairing. Pick one considered typographic voice (below) and stay inside it.
- **Dual same-shaped CTA buttons in competing bright colors** (orange "I'm a Pet Owner" / yellow "I'm a Pet Sitter") — reads as an A/B test, not a decision. Establish one primary action and treat the second as visually secondary.
- **Generic reassurance copy** ("Pawfect Care, Zero Worry", "Trusted pet sitters at your doorstep") — could belong to any pet app. Replace with copy specific to what Pawfect actually does (verified background checks, live photo updates during a stay, in-app-only messaging).

## Visual system

**Color** — one warm neutral base, one dark ink, one restrained accent. Avoid saturated orange/yellow pairs (that's the template signature):

- Base: warm off-white / bone (`#F7F4EF`-ish), not stark white
- Ink: near-black charcoal for text (`#1A1816`-ish), not pure black
- Accent: a single muted terracotta or clay (`#B5603D`-ish) used sparingly — one CTA, one highlight, not the whole hero
- Optional second neutral: deep sage or slate for dark sections / footer

**Typography** — pick one pairing and hold it everywhere:

- Headlines: a confident serif or high-contrast display face (the landonorris.com move — big, editorial, a little dramatic) instead of a generic rounded sans
- Body/UI: a clean grotesk (Inter, General Sans, Söhne-alike) for forms, nav, dashboard text — this is where web-design-guidelines should enforce real hierarchy and contrast, not just "make it bigger"

**Layout & motion** — borrowed from landonorris.com / metic.studio:

- Full-bleed photography sections, generous whitespace, type set large and confidently rather than boxed into cards everywhere
- Scroll-triggered reveals (fade/slide-up as sections enter view) instead of static stacked blocks
- Subtle parallax or image-scale-on-scroll in the hero, not a decorative animated SVG background
- Micro-interactions on hover (underline draws in, image tints, button fills) rather than bounce/scale effects

## Imagery direction

The candid photos already saved in the Samples folder (cat-and-dog nose-to-nose, owner holding dog and cat together, man with golden retriever in a park, sleeping dog in someone's lap) are the right direction — real, warm, natural light, genuine human-pet contact. Use these principles when sourcing or shooting more:

- Real photography only on marketing pages — no illustrated mascots, no icon-style pet avatars in the hero
- Candid over posed: mid-interaction (petting, carrying, playing), not a pet staring straight at camera
- Consistent warm, slightly desaturated color grade across every photo used, so the site feels shot by one person, not stock-aggregated
- The "side screen.jpg" style (tall portrait crop, pet against a single flat color field) is a strong pattern for app-store-style screens or a sitter-profile placeholder, not the homepage hero
- In the product itself (sitter profiles, pet profiles), real uploaded photos will naturally vary in quality — design the photo containers (consistent crop ratio, subtle frame) so that variance doesn't read as inconsistency

## Page structure & components

Rover's functional patterns are worth keeping — just rebuilt in the new visual system, and mapped to Pawfect's actual modules from the project report.

| Page | Purpose | Key pattern to adapt |
| --- | --- | --- |
| Landing | First impression, owner vs. sitter split | Large editorial type over full-bleed real photo, not a search box — save search for the next step |
| Search / Browse sitters | Core discovery (Booking & Scheduling module) | Rover's filter-first search card, restyled with the new palette and real sitter photos |
| Sitter profile | Credibility (Profile & Verification module) | Verified badge as a quiet checkmark + status, not a cartoon icon; bio, skills, rate, radius, reviews |
| Booking flow | Request → Confirmed → In Progress → Completed | Clear single-column flow, one state visible at a time, matches the report's state machine |
| Owner / Sitter dashboard | Manage bookings, messages, calendar | Dense but calm — this is where web-design-guidelines matters most (contrast, spacing, real hierarchy) |
| Messaging | In-app chat scoped to a booking | Minimal chat UI, photo/video updates inline, no decorative elements |
| Checkout | Payment & Payout module | Plain, trustworthy, bank/payment-form conventions — this is not a place for personality |

## Next steps in Claude Code

1. Paste this brief into the Claude Code session for the pawfect project, along with the Samples photos and the two reference URLs.
2. Ask it to read the `frontend-design` skill and propose the concrete style system (exact hex values, font choices, spacing scale) from the direction above — approve this before any page is built.
3. Build the landing page first, since it's the highest-visibility, lowest-logic page and the best test of whether the new direction actually reads as premium rather than templated.
4. Before building the owner/sitter dashboards or booking flow, use `grill-with-docs` / `grilling` / `domain-modeling` to define the TypeScript types for booking status, verification status, and payment status from Section 2.4 of the project report.
5. Build the remaining app screens with `web-design-guidelines` active, checking each finished screen against its use-case spec in Section 3 of the report.
