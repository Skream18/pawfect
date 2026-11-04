# Booking subsystem — refactoring record

## Summary

The booking subsystem is the transactional core of Pawfect. It governs the booking lifecycle across three roles (Pet Owner, Pet Sitter, and the system), covering persistence, the action state machine, sitter availability, and keeping two open screens in step.

The initial code was generated from a high-level product specification. It worked as an in-memory prototype, but live end-to-end testing exposed several problems: database latency, a payment that never left "Processing", a quote that did not follow the sitter's rate, and demo controls that were not synchronised with the backend. Through an iterative human-in-the-loop workflow — testing the running application, reporting what was broken, slow, or missing, and directing the fixes — the baseline was brought to a system backed by Supabase Postgres that is faster and behaves correctly across roles.

## Method

The booking backend was built in a dedicated session. The brief had five points: a real database, action endpoints, minimal auth, frontend wiring, and tests. The generated code was then exercised in the running application, and the corrections were almost entirely behavioural reports from that testing rather than direct edits. Testing was done in the browser as two roles at once (Mei as the Owner and Wing as the Sitter), which is how most of the defects below surfaced.

## Initial baseline and what changed

| Area | Before | After |
| --- | --- | --- |
| Data access | A separate query per booking for its transactions | One `JOIN FETCH` per list, in [BookingJpaRepository](../backend/src/main/java/hk/pawfect/booking/persistence/BookingJpaRepository.java) |
| Owner's booking list | About 9.8 seconds | About 0.37 seconds |
| One booking | About 2.6 seconds | About 0.36 seconds |
| Payment | A charge left in "Processing", so check-in could not start | Instant settlement through [PaymentGateway](../backend/src/main/java/hk/pawfect/payment/PaymentGateway.java) |
| Two open screens | The other window updated only after a manual reload or a 24-hour demo skip | A 5-second poll, and a shared [DemoClock](../backend/src/main/java/hk/pawfect/config/DemoClock.java) |
| Price | A static rate table | The rate for that stay, checked against the profile bounds (HK$50–2,000 a night), plus a 12% service fee from [PricingPolicy](../backend/src/main/java/hk/pawfect/payment/PricingPolicy.java) |

The lifecycle in the code is `PENDING` → `CONFIRMED` (accept) → `IN_PROGRESS` (check-in) → `COMPLETED` (check-out). Payment is not its own status: a confirmed booking becomes payable, and the charge is recorded as a transaction. A request can also end as `DECLINED`, `EXPIRED`, or `CANCELLED`.

## What the generation produced

- The persistence split: `BookingEntity`, `BookingMapper`, `JpaBookingRepository`, and an in-memory repository used by tests, so the domain class stays free of Spring Data.
- The action endpoints and the state machine behind them: request, accept, decline, pay, check in, check out, cancel.
- `ApiExceptionHandler`, including a 409 when the sitter is not free for those nights.
- The HTTP client (`frontend/src/api/http/httpApi.ts`), the Dockerfile, `run.sh`, and `SETUP.md`.
- The test suite: Hibernate/H2 round-trips of every booking state, and controller tests that walk a stay from request to check-out.
- `SitterCalendar` and `UnavailableDateEntity`, which were part of the original brief.

## What was directed by testing

- The five-point brief that scoped the work.
- Supabase Postgres as the database.
- Leaving authentication as the temporary `X-Pawfect-Actor` header. A full JWT / Spring Security / OAuth2 replacement was decided to be a separate piece of work, so this module did not take it on.
- Keeping a real payment provider out of this module. Charges go through `PaymentGateway`; `SimulatedPaymentGateway` succeeds every transaction immediately.
- Each defect below, found by using the app as Mei and Wing (and by timing the list endpoint), and the direction of its fix.
- Removing the static rate stand-in, and introducing `PaymentGateway`, `DemoClock`, the batched queries, and the HikariCP pool settings in `application.yml`.

## Defects found through testing

**1. Payment dead end.** After an owner paid, the booking stayed at "Processing" and check-in and check-out never became available. `SimulatedPaymentGateway.settle` now moves a pending charge through processing to succeeded in the same action, and `BookingService` calls it when the owner pays. Check-in is then allowed.

**2. Stale acceptance.** Wing could accept a request in one window while Mei's dashboard in another stayed on the old status, unless 24 hours of demo time were skipped by hand. The client never asked again, and the browser's clock was not the server's clock. `httpApi.ts` now polls every 5 seconds (`POLL_MS`). Skipping time goes through `DemoClockController`, so both screens and the reply deadline use the same offset.

**3. Slow list (N+1 queries).** The owner's list took about 9.8 seconds. Each booking loaded its transactions in a further query, and the database is in Sydney, so every extra round trip showed up. `BookingJpaRepository` now loads a booking and its transactions in one `left join fetch`. Reads are not wrapped in a read-only transaction, because committing one against that database costs another round trip. The pool keeps idle connections warm (`minimum-idle: 4`, keepalive 60 seconds). The same list then took about 0.37 seconds, and opening one booking fell from about 2.6 seconds to about 0.36 seconds.

**4. Wrong price.** As Mei, the quote did not match the nightly rate on Wing's profile, because a fixed lookup supplied the number. That lookup is gone. The quote and the request take the rate for that stay, reject anything outside HK$50–2,000 (the same bounds as a sitter profile), and add the 12% service fee in `PricingPolicy`. The profile screen and the booking screen therefore use one rule for what a legal rate is. The quote endpoint still receives the amount; it does not yet load the saved `SitterProfile` row itself.
