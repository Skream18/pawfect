# Verification bug report

Pawfect Pet Care & Sitting Management System. These four reports are the defects found in the sitter verification module. Bug-00001 is the authentication OTP report, and Bug-00002 and Bug-00003 are the booking reports, so this module continues at Bug-00004.

## Bug-00004: Resubmit appends a file name, so a revision grows a third document

| Field | Details |
| --- | --- |
| Bug ID | Bug-00004 |
| Title | Resubmit appends a file name, so a revision grows a third document |
| Status | Fixed |
| Severity | Major (the admin no longer has one ID and one proof of address) |
| Product | Pawfect Pet Care & Sitting Management System |
| Component (found in) | Verification: VerificationApplication.resubmit |
| Summary | A revision should replace the government ID, the proof of address, or both. The generated resubmit appended the new name onto the list, and the test expected three names after one replacement. |
| Faulty code | `public void resubmit(Actor sitter, List<String> newDocuments, Instant now) {`<br>`    if (newDocuments == null \|\| newDocuments.isEmpty()) {`<br>`        throw new IllegalArgumentException("Resubmitting needs at least one document");`<br>`    }`<br>`    transition(VerificationAction.RESUBMIT, sitter, now);`<br>`    attach(newDocuments); // documents.addAll(newDocuments)`<br>`    submittedAt = now;`<br>`    claimedBy = null;`<br>`}` |
| Steps to reproduce | 1. In VerificationApplication.java, use the resubmit shown above. Documents are a `List<String>`, and attach adds every new name.<br>2. Submit an application with `"hkid.pdf"` and `"address.pdf"`.<br>3. As the admin, request a revision.<br>4. As the sitter, resubmit `"address-v2.pdf"`.<br>5. The old test encoded this: `VerificationApplicationTest.resubmittingGoesBackToTheQueueUnclaimed` asserted `documents()` has size 3. |
| Expected result | The application returns to SUBMITTED and is unclaimed. It still has two documents: the original government ID (`hkid.pdf`) and the replacement proof of address (`address-v2.pdf`). |
| Actual result | `documents()` was `["hkid.pdf", "address.pdf", "address-v2.pdf"]`. The test asserted `hasSize(3)` and passed, so the extra name was treated as correct. |
| Fix applied | `resubmit` now takes `VerificationDocument` values. It removes the existing document of the same kind and stores the replacement in that slot. The other slot is kept. `resubmittingGoesBackToTheQueueUnclaimed` now asserts size 2, with `hkid.pdf` still present and `address-v2.pdf` in its place. |

## Bug-00005: Demo seed rewrites a decided verification application on every startup

| Field | Details |
| --- | --- |
| Bug ID | Bug-00005 |
| Title | Demo seed rewrites a decided verification application on every startup |
| Status | Fixed |
| Severity | Critical (an administrator's decision is lost on the next boot) |
| Product | Pawfect Pet Care & Sitting Management System |
| Component (found in) | Verification: DemoData.seedApplications |
| Summary | Sample applications were inserted on every startup. That matched an in-memory repository, which was empty after each boot. Once the same ids were stored in Postgres, the insert ran again and wrote the sample state back over a case the administrator had already decided. |
| Faulty code | `// Bookings are seeded only while the table is empty.`<br>`if (bookings.findAll().isEmpty()) {`<br>`    seedBookings(now, today);`<br>`}`<br>`seedApplications(now); // always, including va-submitted, va-under-review, va-approved` |
| Steps to reproduce | 1. In DemoData.run, leave the seedApplications call outside the empty-table check, as shown above.<br>2. Start the backend against Postgres.<br>3. Sign in as Sam and approve or reject Ivy's seeded application (`va-submitted`).<br>4. Stop the backend and start it again.<br>5. Open Ivy's application. |
| Expected result | The decision survives the restart. An approved application stays APPROVED. A rejected application stays REJECTED, with the reason that was saved. |
| Actual result | `seedApplications` saved `va-submitted` again as a fresh SUBMITTED application with the sample file names. The administrator's decision was replaced by the sample row. |
| Fix applied | `DemoData` inserts the sample applications only while `va-submitted` is not already stored. A later startup leaves the saved status, documents, and decision in place. |

## Bug-00006: Document bytes are mapped as blob, so the test database rejects the table

| Field | Details |
| --- | --- |
| Bug ID | Bug-00006 |
| Title | Document bytes are mapped as blob, so the test database rejects the table |
| Status | Fixed |
| Severity | Critical (a verification document cannot be stored, and the controller tests cannot start) |
| Product | Pawfect Pet Care & Sitting Management System |
| Component (found in) | Verification: VerificationDocumentEmbeddable.content |
| Summary | The file bytes have to be stored on the application. The first mapping let Hibernate declare that column as `blob`. The tests use H2 in PostgreSQL mode so the schema matches Supabase, and that mode has no `BLOB` type, so the table was never created. |
| Faulty code | `@Column(nullable = false)`<br>`private byte[] content;`<br><br>`The generated DDL used blob for content.` |
| Steps to reproduce | 1. Map `VerificationDocumentEmbeddable.content` as a `byte[]` column with no `columnDefinition`, so Hibernate emits `blob`.<br>2. `cd backend`<br>3. `./mvnw test -Dtest=VerificationControllerTest`<br><br>The test database is `jdbc:h2:mem:pawfect-test;MODE=PostgreSQL` (`application-test.yml`). |
| Expected result | The schema is created. A submit stores the government ID and the proof of address, and `VerificationRepositoryTest.roundTripsDocumentsAndTheBackgroundCheck` reads the same bytes back. |
| Actual result | Hibernate's DDL was rejected before any document could be inserted: `Unknown data type: "BLOB"`. `VerificationControllerTest` could not store a file. |
| Fix applied | The column is `bytea` (`@Column(nullable = false, columnDefinition = "bytea")`). Postgres stores that type, and H2 in PostgreSQL mode accepts it. The repository test reloads the bytes. The API view still does not return them; the sitter and the admin open the file through the document endpoint. |

## Bug-00007: A one-step approve would verify a sitter before the background check

| Field | Details |
| --- | --- |
| Bug ID | Bug-00007 |
| Title | A one-step approve would verify a sitter before the background check |
| Status | Fixed |
| Severity | Major (a sitter would be shown as Verified with no background check) |
| Product | Pawfect Pet Care & Sitting Management System |
| Component (found in) | Verification: VerificationState approve rule (use case "Approve Documents") |
| Summary | The written use case approved the documents in one step after the administrator opened the case. The generated state machine refuses that: approve is allowed only when the latest background check has passed. A failed check does not reject the application by itself. Following the use case verbatim would have removed that guard. |
| Faulty code | `// The rule the use case described: any claiming admin may approve`<br>`// straight from UNDER_REVIEW.`<br>`Rule.to(VerificationAction.APPROVE, ADMIN, Guards.CLAIMANT,`<br>`        VerificationStatus.APPROVED)` |
| Steps to reproduce | 1. Sign in as the admin (Sam) and open a submitted application.<br>2. Start review.<br>3. Approve immediately, without starting a background check or recording a result.<br>4. Repeat after recording a failed manual check, and approve again. |
| Expected result | Both approves are refused with 409 Conflict (`IllegalTransitionException`). The status stays UNDER_REVIEW. Approve is offered only after the latest check is PASSED. Owners then read APPROVED as Verified. |
| Actual result | Implementing the use case as written would have set the application to APPROVED at step 3, with no background check stored. The landing page describes a background check, and the existing tests refuse this transition. |
| Fix applied | The approve rule was left as `Guards.CLAIMANT.and(Guards.LATEST_CHECK_PASSED)`. The report's labels map onto the existing statuses (`SUBMITTED`, `UNDER_REVIEW`, `REVISION_REQUESTED`, `APPROVED`, `REJECTED`) instead of a second enum. `VerificationServiceTest.approvalBeforeAPassedBackgroundCheckIsRefused` and `aFailedBackgroundCheckDoesNotRejectTheApplication` guard the two cases above. |
