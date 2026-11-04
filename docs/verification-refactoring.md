# Verification subsystem — refactoring record

## Summary

The verification subsystem is how Pawfect decides a pet sitter can be booked. A sitter submits a government ID and a proof of address; an administrator reviews them, runs a background check, and either verifies the sitter, asks for a revision, or refuses the application. Pet owners then see an approved sitter as Verified.

The initial code was generated from the project report. It was a working state machine held in memory: documents were file names, the only HTTP call was a list, and the application disappeared when the process stopped. The use-case spec for this module did not match that machine in several places (a one-click approval, a different set of status names, and no stored files). The directed change kept the tested rules, persisted the application and the file bytes to Postgres, and added the write API the use cases describe. The corrections came from comparing the spec with the existing rules, then from running the test suite against H2 in PostgreSQL mode.

## Method

The verification domain was already in the codebase when this module was taken on. The brief was the four use cases (Reset Password is documented separately; this note covers Create/Update Sitter Profile, Submit Verification Documents, and Verify Sitter Application) plus an instruction to plan the mismatches before coding. The implementation followed that plan. Follow-up was a request for at least fifteen cases against `VerificationService`, which is now `VerificationServiceTest` (27 cases). The sitter and admin screens in the browser still use the mock; what was exercised here is the Java API and its tests, not a two-window browser session.

## Initial baseline and what changed

| Area | Before | After |
| --- | --- | --- |
| Store | A `ConcurrentHashMap` in [the old repository](../backend/src/main/java/hk/pawfect/verification/VerificationRepository.java), rebuilt on every startup | Postgres via [JpaVerificationRepository](../backend/src/main/java/hk/pawfect/verification/persistence/JpaVerificationRepository.java). The domain class still has no Spring Data types |
| Documents | A list of file-name strings, appended again on resubmit | Two slots, `GOVERNMENT_ID` and `PROOF_OF_ADDRESS`, each with media type, size, and bytes ([VerificationDocument](../backend/src/main/java/hk/pawfect/verification/VerificationDocument.java)). A resubmit replaces the matching slot |
| API | `GET /api/verification-applications` only | Submit, resubmit, start review, background check, record result, request revision, approve, reject. `?pending=true` is the queue (`SUBMITTED` and `UNDER_REVIEW`) |
| Who may submit | Any caller who could construct the domain object | An activated sitter account with a saved profile. A second open application is refused. After a rejection, a new one is allowed once `reapplyAfter` has arrived |
| Report wording | The spec said Pending Review, Verified, and Verification Failed, and approved in one step | The enum is unchanged: `SUBMITTED`, `UNDER_REVIEW`, `REVISION_REQUESTED`, `APPROVED`, `REJECTED`. Approve still requires a passed background check. Owners read `APPROVED` as Verified |
| Demo data | Applications were inserted again on every boot, which is harmless in memory and destructive once rows persist | Seeded only while those ids are absent ([DemoData](../backend/src/main/java/hk/pawfect/config/DemoData.java)) |

Sign-in is still the `X-Pawfect-Actor` header. Replacing it was left out of this module, as it was for bookings.

## What the generation produced

- The state machine in [VerificationState](../backend/src/main/java/hk/pawfect/verification/VerificationState.java) and [VerificationApplication](../backend/src/main/java/hk/pawfect/verification/VerificationApplication.java): claim the case, start a manual or provider check, record a manual result, request a revision, approve, reject, resubmit.
- The rule that approval needs the latest background check to have passed, and that a failed check does not reject the application by itself.
- The read API and [VerificationApplicationView](../backend/src/main/java/hk/pawfect/api/VerificationApplicationView.java), including `allowedActions` for the caller.
- The in-memory repository, marked as temporary until a database existed.
- The exhaustive actor/action tests in `VerificationApplicationTest`, which still guard the same transitions.

## What was directed

- The use-case text, and the decision to change the spec where it disagreed with the machine rather than delete the background check or rename the statuses.
- One 6-digit reset code, an unknown-email reply that does not reveal whether the account exists, and an activated sitter account as the profile precondition. Phone reset and the personal-profile module (report 3.1.3) were left out. Those account rules are in [profile-verification-and-password-reset.md](profile-verification-and-password-reset.md).
- Storing the files, not only their names, and requiring both kinds on the first submit.
- Postgres, with the same entity/mapper/repository split bookings already use.
- The fifteen-plus service cases, after the first controller tests only covered three paths.

## Defects found while making the use cases real

**1. The spec would have skipped the check.** "Approve Documents" was one step after the administrator opened the case. The generated machine refuses that, and the landing page describes a background check. Approval was left behind the passed check. The report's words map onto the existing statuses instead of a second enum.

**2. Resubmit grew a third file name.** The generated `resubmit` appended whatever strings it was given, and the test expected three names after one replacement. A revision is a replacement of the ID, the address proof, or both. The list stays at two documents, and the other slot is kept.

**3. Seeding would have reset live rows.** The in-memory repository was empty on every startup, so `DemoData` inserted the sample applications unconditionally. After the move to Postgres that insert would have run again and written the sample state back over a case an administrator had already decided. Seeding now runs only when `va-submitted` is not already stored. Bookings were already guarded the same way.

**4. The file column was not a type the test database accepts.** The first mapping emitted `blob`. H2, started in PostgreSQL mode to match Supabase, rejected the DDL with `Unknown data type: "BLOB"`, and `VerificationControllerTest` could not insert a document. The column is `bytea` ([VerificationDocumentEmbeddable](../backend/src/main/java/hk/pawfect/verification/persistence/VerificationDocumentEmbeddable.java)), which Postgres stores and which that H2 mode accepts. The repository test reloads the bytes, because the API view deliberately leaves them out.

## Design principles and verification evidence

The implementation applies the principles from the project report where they fit the existing design:

- **Open-Closed Principle:** verification transitions are declared as `Rule` values in `VerificationState` and evaluated by the generic `StateMachine`; adding a state-specific rule does not require changing the transition engine. `VerificationApplicationTest` exhaustively compares declared allowed actions with actual transition behavior.
- **Single Responsibility Principle:** `VerificationApplication` owns domain invariants and transitions, `VerificationService` orchestrates repositories and actor preconditions, persistence mappers translate storage, and `VerificationController` translates HTTP requests and responses. The service, repository, and controller tests exercise these boundaries independently.
- **Dependency Inversion Principle:** `VerificationService` depends on `VerificationRepository`, `SitterProfileRepository`, and `ActivatedSitters` abstractions, while `VerificationController` receives its repository, service, actor resolver, and clock. Unit tests use in-memory implementations and deterministic time; repository tests use the H2 adapter.

Reproducible checks:

- `cd backend && ./mvnw verify` — backend tests, JaCoCo report, and the 85% line-coverage gate.
- `cd frontend && npm test` — frontend verification-rule and document-upload tests.
- `cd frontend && npm run build && npm run lint` — frontend type/build and lint checks.
