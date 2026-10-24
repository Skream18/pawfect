# Pawfect

Pawfect is a pet-sitting platform for Hong Kong. Pet owners find a sitter who has passed ID and background checks, book a stay, pay, and get photo updates while they're away. Sitters apply, get verified by a Pawfect admin, accept requests and get paid after each stay.

This repository is the group project's working prototype: a designed website and app front end, plus a Java domain model for the booking, verification and payment rules described in `Pawfect-Group-Project-Report.pdf` (sections 2.4 and 3).

**Fastest way to run the whole app (frontend + real backend) with one command: see [SETUP.md](SETUP.md).**

---

## What's been built so far

| Part | Status |
| --- | --- |
| **Design system** | Colours, type (Zodiak and Schibsted Grotesk), spacing, buttons, fields, status chips and photo frames. See it at `/styleguide`. |
| **Landing page** | Hero, the scroll-driven "How we check every sitter" and "How a stay works" sections, the sitter section and footer. |
| **Loading screen** | The "Pawfect" wordmark fills with a kiln-coloured wave on first load, then zooms away to reveal the page. |
| **Pet-owner screens** | Search sitters, sitter profile, send a booking request, booking timeline, chat, pay for a booking, leave a review, a dashboard of all bookings, and direct messages with sitters. |
| **Sitter screens** | Profile, verification application (documents), requests dashboard with accept/decline, booking detail with check-in/out and photo updates, direct messages with owners, calendar and earnings. |
| **Admin screens** | Verification queue and application review: start review, background check, request a revision, approve or reject. |
| **Java backend** | Spring Boot domain model with state machines for bookings, sitter verification and payments, persisted to a real (Supabase-hosted) Postgres database, 990+ automated tests, and an OpenAPI spec the front end's types are generated from. |

**What's real vs. mock today:** bookings and the sitter's calendar are real. Sending a request, blocked days, accepting/declining, cancelling, paying, and checking in/out all go through the backend and persist to Postgres (see [SETUP.md](SETUP.md) to run it). Payments are simulated and always go through. Booking chat, review text, sitter profiles and search, verification and sign-in are still mocked in the browser. **Not built yet:** a real auth server, real email, and a real payment provider. Everything still temporary is labelled as such in the code (see *Swapping in the real backend* below).

---

## Run it on your computer

### 1. Install the tools

| Tool | Needed for | Version |
| --- | --- | --- |
| [Node.js](https://nodejs.org) (includes npm) | The website and app (required) | 20.19 or newer, or 22.12 or newer |
| [Java JDK](https://adoptium.net) | The backend, if not using Docker (optional — see [SETUP.md](SETUP.md)) | 25 |
| Git | Getting the code | any |

Check what you have:

```bash
node -v
```

```bash
npm -v
```

You **don't** need to install Maven. The backend includes a wrapper (`mvnw`) that downloads the right version itself.

### 2. Get the code

```bash
git clone <your-repo-url> pawfect
```

### 3. Start the website and app

```bash
cd pawfect/frontend
```

```bash
npm install
```

```bash
npm run dev
```

Open **http://localhost:5173** in your browser. Most of the app runs on mock data and needs no backend — but booking screens (send a request, accept/decline, pay, check in/out) now call the real Java backend, so they need step 4 running too.

To stop it, press `Ctrl + C` in the terminal.

### 4. Start the Java backend

**Fastest way:** [SETUP.md](SETUP.md) — one command (`./run.sh`) starts both the frontend and a Dockerized backend together, pointed at the team's Supabase database.

To run the backend on its own instead, it needs a Postgres database (the team uses a shared Supabase project — ask a teammate for the connection details) configured in `backend/.env` (copy `backend/.env.example` first), then in a second terminal:

```bash
cd pawfect/backend
```

On macOS or Linux:

```bash
./mvnw spring-boot:run
```

On Windows (Command Prompt or PowerShell):

```bash
mvnw.cmd spring-boot:run
```

The API runs on **http://localhost:8080**. The first run downloads Maven and the libraries, so it takes a few minutes. While both are running, the website forwards `/api` requests to it. Try it:

```bash
curl -H "X-Pawfect-Actor: SITTER:wing" http://localhost:5173/api/bookings
```

`X-Pawfect-Actor` is a temporary stand-in for sign-in: `ROLE:userId`, where the role is `OWNER`, `SITTER` or `ADMIN`. (A teammate is replacing it with real JWT/OAuth2 auth separately.)

---

## Using the demo

### Signing up and logging in (mocked)

The owner, sitter and admin screens need you to be signed in. The profile button at the top right offers **Create an account** (on a first visit) or **Log in**.

- **Sign up:** choose **pet owner** or **pet sitter**, enter your email, enter the 6-digit code, then add your name and a password. You're signed in straight away and stay signed in until you sign out. Owners land on their bookings; sitters land on their verification application.
- **Log in:** email and password, then a 6-digit code sent to that email.
- **One email, one role.** An email registered as a pet owner can't also register as a sitter, and the other way round.
- **No real email is sent yet.** A **Demo inbox** box in the corner shows the code the email would contain.
- **Google and Apple** buttons are shown but don't work yet.
- **Codes:** a code lasts 10 minutes and allows 5 wrong tries. You can ask for a new one after 30 seconds.

Accounts are saved in your browser (`pawfect.auth` in localStorage), apart from the demo data. **Reset demo data** doesn't delete them.

**Demo accounts.** Each seeded person can log in with `<id>@demo.pawfect.hk` and the password `pawfect-demo` (it's in `frontend/src/auth/demoAccounts.ts`):

| Role | Emails |
| --- | --- |
| Pet owner | `mei@`, `kit@`, `ada@` |
| Sitter | `ivy@`, `tom@`, `joe@`, `lena@`, `ravi@`, `wing@`, `daniel@` |
| Admin | `sam@` |

Mei has bookings in every state, Ivy is a new sitter who hasn't applied, Wing is an approved sitter, and Sam verifies sitters.

A **Demo bar** sits at the top of every app screen:

| Control | What it does |
| --- | --- |
| **Switch to** | Sign straight in as another seeded person, skipping the code: owners (Mei, Kit, Ada), sitters at every verification stage (Ivy, Tom, Joe, Lena, Ravi, Wing, Daniel), or Sam the admin. |
| **Skip 24 hours** | Moves the demo clock forward. Unanswered requests expire, unpaid bookings are cancelled, and money in flight settles. |
| **Reset demo data** | Puts everything back to the starting data. |

**Messages.** Owners can message any verified sitter from their profile (**Message Wing**), before booking. Both sides get a **Messages** inbox with unread counts. Each conversation has a demo box to reply as the other person, or to switch to their side. To watch messages arrive live, open the site in two browser tabs, be Mei in one and Daniel in the other, and write to each other.

Each booking page also has a **Demo controls** box that lets you act for the other person (for example "Wing: accept request") and skip to the stay, so you can walk one booking all the way from request to review. Demo data is saved in your browser, so it survives a refresh.

**A good tour:** Find a sitter, then open Wing, request a booking, accept it as Wing, pay, skip to the stay, check in, check out and leave a review. Then switch to Sam (admin) and approve Tom's application.

---

## Useful commands

Run these in `frontend/`:

| Command | What it does |
| --- | --- |
| `npm run dev` | Starts the development server at http://localhost:5173 |
| `npm run build` | Type-checks and builds the production site into `frontend/dist` |
| `npm run preview` | Serves the production build locally |
| `npm run lint` | Checks the code with oxlint |
| `npm run gen:api` | Regenerates `src/api/schema.ts` from `backend/openapi.json` |
| `npm run photos` | Re-grades the photos in `Samples/` into `public/photos` (only needed if you add photos) |

Run these in `backend/` (use `mvnw.cmd` on Windows):

| Command | What it does |
| --- | --- |
| `./mvnw spring-boot:run` | Starts the API on port 8080, with demo data |
| `./mvnw test` | Runs all backend tests and rewrites `openapi.json` |

**After changing the Java model:** run `./mvnw test` in `backend/`, then `npm run gen:api` in `frontend/`. The TypeScript types then match the Java ones again. If a status was added or removed, the front-end build fails until its wording is added to `src/api/labels.ts`. That's deliberate.

---

## Project layout

```
pawfect/
├── README.md                  you are here
├── design-brief.md            the visual direction
├── GLOSSARY.md                the words we use (booking, stay, check out, refund…)
├── docs/adr/                  decisions worth remembering
├── Samples/                   original reference photos
├── backend/                   Spring Boot (Java 25)
│   ├── src/main/java/hk/pawfect/
│   │   ├── booking/           booking state machine (Pending → Confirmed → In progress → Completed…)
│   │   ├── verification/      sitter application state machine and background checks
│   │   ├── payment/           transactions: charges, refunds, payouts
│   │   ├── statemachine/      the shared rule engine
│   │   └── api/               read-only REST endpoints
│   └── openapi.json           the API contract the front end's types come from
└── frontend/                  React + TypeScript + Vite
    ├── public/photos/         graded photos used on the site
    └── src/
        ├── api/               API client, generated types, provisional types, and the mock server
        ├── app/               app shell and demo bar
        ├── auth/              sign-up / log-in: the AuthApi interface, the mock, demo accounts and demo inbox
        ├── booking/           booking detail, timeline and chat (shared by owners and sitters)
        ├── components/        buttons, fields, chips, photos, loader
        ├── messages/          direct messages between owners and sitters
        ├── intro/             first-load loading screen
        ├── motion/            scroll and reveal animation
        ├── pages/             landing, owner, sitter and admin screens
        ├── styles/            design tokens and CSS
```

---

## Changing things

**Scroll speed of "How a stay works".** In `frontend/src/styles/tokens.css`, `--stage-travel` is how far you scroll for each of the four steps. Smaller is faster. It's currently `16vh`, about a sixth of the screen height per step. Halve it to double the speed, or double it to slow down. The same setting paces "How we check every sitter", where each check slides in after one `--stage-travel` of scrolling.

**Smooth-scroll feel across the whole page.** In `frontend/src/motion/motion.ts`, the Lenis options control this. For example, `new Lenis({ anchors: true, wheelMultiplier: 1.5 })` makes each mouse-wheel notch travel 50% further everywhere.

**Hero background photos.** In `frontend/src/pages/landing/Hero.tsx`, `BACKGROUNDS` lists the photos the hero fades between, and `SLIDE_MS` is how long each one shows (10 seconds). New photos go in `Samples/`, then run `npm run photos` to make the web-sized versions. How strongly they show through is `--hero-bg-opacity` in `tokens.css`.

**Heading colour.** `--heading` in `frontend/src/styles/tokens.css` sets the colour of the main landing headings.

**Paw-print trail.** Orange paw prints follow the mouse on every page: full strength on the landing page, faint (15%) on the owner, sitter and admin pages. `PAW_TRAIL` at the top of `frontend/src/components/PawTrail.tsx` holds the colour, the two strengths (`opacity`), how many prints show at once, the fade time, and the distance and time between prints. To remove it, delete `<PawTrail />` from `App.tsx`.

**Turn off the loading screen.** Set `INTRO_ENABLED = false` in `frontend/src/intro/introGate.ts`.

---

## Swapping in the real backend

The screens never talk to the mock directly. They call one interface, `frontend/src/api/client.ts`, which points at `mockApi` today. To go live:

1. Write an HTTP version of `PawfectApi` (fetch plus the signed-in user) and export it as `api` in `client.ts`.
2. Write an HTTP version of `AuthApi` (`frontend/src/auth/types.ts` lists every call and the error codes the screens expect) and export it as `authApi` in `frontend/src/auth/client.ts`. The server sends the emails. The screens and `AuthProvider` stay as they are.
3. Delete `frontend/src/api/mock/`, `frontend/src/auth/mockAuth.ts`, the demo inbox (`auth/DemoInbox.tsx`, `auth/inbox.ts`), the demo bar (`src/app/DemoBar.tsx`) and the demo panels. Remove `signInAsDemo` from `AuthProvider`.
4. Move the types listed at the top of `frontend/src/api/provisional.ts` into the Java model, regenerate, and delete them from that file.

The booking and verification rules live **only in Java**. The front end shows whichever actions the server sends in `allowedActions`. `docs/adr/0001-transition-rules-live-in-java.md` explains why.

---

## Known limitations

- **Sign-in is mocked.** Accounts, passwords (salted SHA-256) and sessions live in your browser. Codes show in the demo inbox instead of being emailed. Google and Apple sign-in aren't wired up.
- **Non-booking data isn't permanent.** Mocked features (messaging, reviews, sign-in) keep their data in your browser. Bookings persist to Postgres.
- **Payments are simulated.** No card or WeChat Pay details are collected; every charge, refund and payout succeeds straight away (`SimulatedPaymentGateway`).
- **The demo clock is per backend.** "Skip" moves your browser's clock and your own backend's clock together. Bookings live in the shared database, so skipping can expire or complete bookings your teammates also see.
- **Search doesn't know about blocked days yet.** Sitter search runs on the mock, so a sitter can appear for dates they've blocked. The request page then tells the owner they aren't available.
- **Photos.** The sample photos are low resolution, and some need their licences checked before launch. `Samples/pic 4.jpg` carries a stock watermark, so it's excluded from the site.

## Frontend-only mock mode

Set VITE_API_MODE=mock in frontend/.env.local and restart the frontend dev server. Bookings, reviews, calendar actions and demo clock controls then use browser mock data without the Java backend. Changes persist in this browser; Reset demo data restores the seeded examples. To use the backend again, remove this setting or set VITE_API_MODE=backend, then restart the dev server.

## Review and reporting demo

In frontend mock mode, switch to Mei and open a completed booking to submit a 1?5 star rating and optional comment. Reviews cannot be edited or submitted twice. Individual reviews appear immediately; the sitter average appears after three visible reviews.

Use Report review on a sitter profile or booking, or Report user on a sitter profile or booking. Select a reason and enter details. My reports shows pending reports and resolved decisions.

Switch to Sam (admin), open Reports, and record an investigation outcome: dismiss, warn, or suspend. Reviews may also be removed after investigation. Removed reviews no longer count toward the average, but their bookings remain reviewed. Historical sample reviews without a linked account support content removal only. Warning, suspension, and report outcome notices appear in the relevant person's app. Suspended accounts cannot use mock app features and sitters disappear from search. Reset demo data clears these test decisions.

Reports, account restrictions, and notifications are browser-only demonstrations; there is no moderation server or email delivery. Existing browser data is preserved when reporting is first enabled.

Run `npm run test:moderation` in frontend/ for focused review and reporting checks.

### Report evidence and account history

Report forms accept up to three PNG, JPEG, WebP, or PDF files, each no larger than 512 KB. Images show previews; all files can be downloaded from the submitted report by the reporter or admin. Files stay in browser storage. File content, type, size, and count are validated. If storage is full or disabled, submission fails visibly without creating a partial report; moderation decisions also roll back if they cannot be persisted.

As Sam, use Accounts to browse account histories or follow the account links inside a report. The admin-only timeline includes available booking lifecycle events, payment records, written and received reviews (including removals), reports and decisions, booking and direct messages, and sitter verification records. Filter by activity type. Existing records without a linked account are not attributed by display name. Earlier sign-ins, profile edits, and unrecorded status transitions cannot be reconstructed; the page states this limitation.
