# Pawfect

Pawfect is a pet-sitting platform for Hong Kong. Pet owners find a sitter who has passed ID and background checks, book a stay, pay, and get photo updates while they're away. Sitters apply, get verified by a Pawfect admin, accept requests and get paid after each stay.

This repository is the group project's working prototype: a designed website and app front end, plus a Java domain model for the booking, verification and payment rules described in `Pawfect-Group-Project-Report.pdf` (sections 2.4 and 3).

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
| **Java backend** | Spring Boot domain model with state machines for bookings, sitter verification and payments, 991 automated tests, and an OpenAPI spec the front end's types are generated from. |

**Not built yet:** real sign-in, a database, and real payments. The app screens run on **mock data in the browser**, with no backend needed. Everything that's temporary is labelled as such in the code (see *Swapping in the real backend* below).

---

## Run it on your computer

### 1. Install the tools

| Tool | Needed for | Version |
| --- | --- | --- |
| [Node.js](https://nodejs.org) (includes npm) | The website and app (required) | 20.19 or newer, or 22.12 or newer |
| [Java JDK](https://adoptium.net) | The backend (optional) | 25 |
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

Open **http://localhost:5173** in your browser. That's all you need: the app runs on mock data, so the backend doesn't have to be running.

To stop it, press `Ctrl + C` in the terminal.

### 4. (Optional) Start the Java backend

In a second terminal:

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

`X-Pawfect-Actor` is a temporary stand-in for sign-in: `ROLE:userId`, where the role is `OWNER`, `SITTER` or `ADMIN`.

---

## Using the demo

There's no sign-in yet. Instead:

- **"Find a sitter"** takes you into the pet-owner screens as **Mei**, who has bookings in every state.
- **"Become a sitter"** takes you into the sitter screens as **Ivy**, a new sitter who hasn't applied yet.
- **"Staff: verify sitters"** in the footer takes you into the admin screens as **Sam**.

A **Demo bar** sits at the top of every app screen:

| Control | What it does |
| --- | --- |
| **Switch to** | Become another person: owners (Mei, Kit, Ada), sitters at every verification stage (Ivy, Tom, Joe, Lena, Ravi, Wing, Daniel), or Sam the admin. |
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
        ├── booking/           booking detail, timeline and chat (shared by owners and sitters)
        ├── components/        buttons, fields, chips, photos, loader
        ├── messages/          direct messages between owners and sitters
        ├── intro/             first-load loading screen
        ├── motion/            scroll and reveal animation
        ├── pages/             landing, owner, sitter and admin screens
        ├── styles/            design tokens and CSS
        └── viewAs/            the temporary stand-in for sign-in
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
2. Delete `frontend/src/api/mock/`, the demo bar (`src/app/DemoBar.tsx`), the demo panels and `src/viewAs/`.
3. Move the types listed at the top of `frontend/src/api/provisional.ts` into the Java model, regenerate, and delete them from that file.

The booking and verification rules live **only in Java**. The front end shows whichever actions the server sends in `allowedActions`. `docs/adr/0001-transition-rules-live-in-java.md` explains why.

---

## Known limitations

- **No sign-in.** "Viewing as" is a demo stand-in.
- **Data isn't permanent.** The mock keeps it in your browser, and the backend keeps it in memory until it restarts.
- **Payments are simulated.** No card or WeChat Pay details are collected.
- **Photos.** The sample photos are low resolution, and some need their licences checked before launch. `Samples/pic 4.jpg` carries a stock watermark, so it's excluded from the site.
