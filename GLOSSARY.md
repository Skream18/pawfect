# Pawfect

Pawfect matches pet owners in Hong Kong with checked pet sitters, and handles the booking, the stay, messaging and payment between them.

## People

**Owner**:
A person who books a sitter to look after their pets.
_Avoid_: Customer, client, pet parent

**Sitter**:
A person who looks after other people's pets through Pawfect, once their verification application is approved.
_Avoid_: Carer, provider, walker

**Admin**:
A Pawfect staff member who reviews verification applications and handles reports.
_Avoid_: Moderator, operator

## Booking

**Booking**:
An owner's arrangement with one sitter for one stay, from the first request until it ends.
_Avoid_: Order, reservation, appointment

**Stay**:
The period of care a booking covers, from its start date to its end date.
_Avoid_: Job, session, service period

**Pending**:
A booking the owner has sent and the sitter hasn't answered yet; shown to people as "Awaiting reply".
_Avoid_: Requested, booking request, open

**Reply deadline**:
The moment a pending booking expires if the sitter hasn't answered: 24 hours after it was sent, or the start of the stay if that comes first.
_Avoid_: Response window, SLA

**Confirmed**:
A booking the sitter has accepted, whose dates are held on the sitter's calendar.
_Avoid_: Accepted, booked

**Payment deadline**:
The moment a confirmed booking is cancelled if it still hasn't been paid for: 24 hours after confirmation, or the start of the stay if that comes first.

**Check in**:
The sitter marking that the stay has begun, which puts the booking in progress.
_Avoid_: Start job

**In progress**:
A booking whose stay has begun and not yet ended.
_Avoid_: Active, ongoing

**Check out**:
The sitter marking that the stay has ended, which completes the booking.
_Avoid_: Checkout, finish

**Completed**:
A booking whose stay has ended, after which the owner can leave a review.
_Avoid_: Done, closed, finished

**Declined**:
A booking the sitter turned down, or that was turned down automatically because the sitter accepted overlapping dates.
_Avoid_: Rejected, refused

**Expired**:
A booking that ended because its reply deadline passed without an answer.
_Avoid_: Timed out, lapsed

**Cancelled**:
A booking ended early by the owner or sitter before the stay began, or because it wasn't paid for in time.
_Avoid_: Canceled, withdrawn, voided

## Payment

**Pay for booking**:
The owner's step of paying for a confirmed booking.
_Avoid_: Checkout, charge, purchase

**Transaction**:
A single movement of money for a booking: a booking charge, a refund or a sitter payout.
_Avoid_: Payment (on its own), transfer

**Booking charge**:
The transaction that takes the owner's payment for a booking.

**Refund**:
The transaction that returns everything the owner paid for a cancelled booking, to the payment method they used.
_Avoid_: Reimbursement, chargeback

**Sitter payout**:
The transaction that pays the sitter for a completed booking.
_Avoid_: Disbursement, settlement

**Service fee**:
Pawfect's charge, added on top of the sitter's price for the stay and paid by the owner.
_Avoid_: Commission, platform fee

**Payment summary**:
The single payment state a booking shows, worked out from its transactions.
_Avoid_: Payment status

## Verification

**Verification application**:
A sitter's submitted documents and the admin review of them, which decides whether the sitter can appear in search.
_Avoid_: Verification request, onboarding

**Revision request**:
An admin asking a sitter to correct or add to their application before it can be decided.
_Avoid_: Resubmission request

**Background check**:
A check of the sitter's background, run by an admin or a background-check provider, that must pass before an application can be approved.
_Avoid_: Screening, vetting

**Approved**:
A verification application that has been accepted; approved sitters appear in search and are shown to owners as "Verified".
_Avoid_: Verified (as a separate state), accepted
