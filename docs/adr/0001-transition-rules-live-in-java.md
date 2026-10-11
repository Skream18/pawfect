# Transition rules live only in Java; the API sends allowed actions

Booking, verification and transaction states, and the rules for moving between them, are defined once in the Spring Boot backend. Every API resource includes `allowedActions`, computed for the current user's role, and the frontend shows actions only from that list. The frontend never holds its own copy of the transition table. Its status and action types are generated from the OpenAPI spec, so a rule change in Java can't leave a screen offering a move the server will refuse.

## Considered options

- **Publish the full transition table for the frontend to evaluate:** rejected. Guards depend on server-side facts the client doesn't reliably have, such as the server clock, overlapping bookings and the state of payments, so the two copies would drift.
