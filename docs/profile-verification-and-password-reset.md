# Password reset, sitter profile, and verification

Java API for four use cases from the project report: Reset Password, Create/Update Sitter Profile, Submit Verification Documents, and Verify Sitter Application. Sign-in is still the `X-Pawfect-Actor` header. These endpoints do not replace it, and the React screens still use their mock for profiles and verification.

## Changes from the written use cases

The report text and the code that was already tested did not match in a few places. The API follows the notes below.

**Reset Password, not Update Password.** The flow is for someone who is not signed in. Changing a password while signed in, which would require the current password, is a different use case and is not implemented.

**One 6-digit code.** The report says both "reset token" and "verification code". There is one secret: a 6-digit code, the same shape as sign-up and log-in. It lasts 10 minutes, allows 5 wrong tries, and a new code can be requested 30 seconds after the previous one. Requesting a new code cancels the previous one. The code is single-use. Reset does not sign the user in.

**Unknown emails get the same reply.** `POST /api/auth/password-reset` always returns "If that email is registered, we sent a code." A missing account is not a different error. A badly formed address is a 400, "Enter a valid email address."

**No phone reset.** The steps only collect an email. SMS is not part of this API.

**Password rule.** At least 8 characters, the same rule as registration. A shorter password is "Use at least 8 characters."

**Mail is a port.** `MailSender` is the seam a real mailbox would implement. `LoggingMailSender` writes the message, including the code, to the server log and keeps it in memory for tests. Nothing is sent over SMTP. The code is stored only as a BCrypt hash.

**Sitter profile fields.** District (one of the Hong Kong districts the form already lists), a bio of at least 40 characters, at least one skill, at least one pet type (`DOG`, `CAT`, `BIRD`, `SMALL_ANIMAL`), a nightly rate from HK$50 to HK$2,000, and a radius from 1 to 20 km. The review screen is UI only. The server accepts one save. The response includes `documentsRequired: true` until that sitter has a verification application. That flag is the notification to upload documents. The personal-profile precondition (report 3.1.3) is not enforced, because that module is not in the backend. The check that is enforced is an activated sitter account.

**Verification statuses stay as they were.** The report's words map onto the existing enum:

| Report | API status | Meaning |
| --- | --- | --- |
| Pending Review | `SUBMITTED` | In the admin queue, not claimed |
| (admin has opened the case) | `UNDER_REVIEW` | Claimed by that admin |
| Request Revision | `REVISION_REQUESTED` | Sitter must resubmit, with a note and optional deadline |
| Verified | `APPROVED` | `approved` is true. Owners are shown a Verified badge |
| Verification Failed | `REJECTED` | Sitter is told the reason, and optionally when they may apply again |

Approve still requires a passed background check. A failed check does not reject the application by itself. The admin then requests a revision or rejects it. The first submission needs both a government ID and a proof of address (PDF, JPEG, or PNG, at most 10 MB each). A resubmit replaces one or both of those files and needs at least one. The bytes are stored in Postgres. Approved and rejected applications are kept.

## Reset Password

No `X-Pawfect-Actor` header.

```http
POST /api/auth/password-reset
{ "email": "mei@demo.pawfect.hk" }
```

```http
POST /api/auth/password-reset/confirm
{ "email": "mei@demo.pawfect.hk", "code": "123456", "newPassword": "a-new-password" }
```

| Situation | HTTP | `detail` or `message` |
| --- | --- | --- |
| Request accepted, whether or not the email exists | 200 | If that email is registered, we sent a code. |
| Code does not match, or there is no outstanding code | 400 | invalid code try again |
| Code older than 10 minutes | 400 | This code has expired. Request a new one. |
| Five wrong codes already tried | 400 | Too many tries. Request a new one. |
| Password shorter than 8 characters | 400 | Use at least 8 characters. |
| Password updated | 200 | Password updated. You can log in with the new password. |

A second request within 30 seconds returns the same 200 and does not send another code, so the reply does not reveal that the address is registered. Demo accounts from the README are seeded (`mei`, `kit`, `ada`, `ivy`, `tom`, `joe`, `lena`, `ravi`, `wing`, `daniel`, `sam` at `<id>@demo.pawfect.hk`, password `pawfect-demo`) so reset can be tried without a registration API. There is still no log-in endpoint: confirming the reset replaces the stored hash, which is what a later log-in would check.

## Create/Update Sitter Profile

Header `X-Pawfect-Actor: SITTER:<userId>`. The account must exist, be a sitter, and be activated. An owner or admin receives 403.

```http
GET /api/sitter-profile
```

204 when the sitter has not saved a profile yet.

```http
PUT /api/sitter-profile
{
  "districtId": "tai-hang",
  "bio": "I look after dogs and cats in Tai Hang, including overnight stays and midday walks.",
  "skills": ["Overnight stays"],
  "petTypes": ["DOG", "CAT"],
  "nightlyRate": { "amountMinor": 22000, "currency": "HKD" },
  "radiusKm": 5
}
```

`amountMinor` is cents. HK$220 is `22000`. `documentsRequired` is true when that sitter has no verification application. Saving again overwrites the same profile. Search and the public sitter page are still mocked, and a booking request still sends its own nightly rate.

District ids: `tai-hang`, `causeway-bay`, `wan-chai`, `north-point`, `sai-ying-pun`, `kennedy-town`, `tsim-sha-tsui`, `mong-kok`, `kowloon-city`, `sha-tin`, `tseung-kwan-o`, `sai-kung`.

## Submit Verification Documents

The sitter needs a saved profile. Otherwise the response is 409, "Complete your sitter profile before submitting documents". A sitter who already has an application that is not a finished rejection receives 409, "You already have a verification application". After a rejection, a new application is allowed once `reapplyAfter` has arrived (or immediately, if no date was set).

```http
POST /api/verification-applications
Content-Type: multipart/form-data

governmentId:   a PDF, JPEG, or PNG, up to 10 MB
proofOfAddress: a PDF, JPEG, or PNG, up to 10 MB
```

A text file, an empty file, or a file over 10 MB is 400. The messages match the form: "Upload a PDF, JPG or PNG file." and "That file is over 10 MB. Upload a smaller scan or photo." The response lists each file's kind, name, media type, and size. It does not return the bytes.

After a revision request, replace one or both files:

```http
POST /api/verification-applications/{id}/resubmit
Content-Type: multipart/form-data
```

`governmentId` and `proofOfAddress` are each optional, and at least one is required. The application returns to `SUBMITTED` and is no longer claimed.

## Verify Sitter Application

Admins use `X-Pawfect-Actor: ADMIN:sam`. `GET /api/verification-applications` lists every application for an admin, and only their own for a sitter. `GET /api/verification-applications?pending=true` is the queue: `SUBMITTED` and `UNDER_REVIEW`. Decided applications stay in the unfiltered list.

| Action | Request |
| --- | --- |
| Claim the case | `POST /api/verification-applications/{id}/start-review` |
| Start a check | `POST /api/verification-applications/{id}/background-check` with `{ "method": "MANUAL" }` or `"PROVIDER"` |
| Record a manual result | `POST /api/verification-applications/{id}/background-check/result` with `{ "passed": true }` |
| Request Revision | `POST /api/verification-applications/{id}/request-revision` with `{ "note": "The address proof is cut off", "deadline": "2026-11-08" }` |
| Approve | `POST /api/verification-applications/{id}/approve` |
| Verification Failed | `POST /api/verification-applications/{id}/reject` with `{ "reason": "The ID document has expired", "reapplyAfter": "2027-05-01" }` |

`deadline` and `reapplyAfter` may be omitted. `note` and `reason` may not. Approve before a passed background check is 409. Only the admin who claimed the case can decide it.

## Try it

Start the backend (see [SETUP.md](../SETUP.md)), then:

```bash
curl -s -X POST http://localhost:8080/api/auth/password-reset \
  -H 'Content-Type: application/json' \
  -d '{"email":"ivy@demo.pawfect.hk"}'
```

The six-digit code is in the backend log, on the line that starts `Demo mail to ivy@demo.pawfect.hk`. Confirm with:

```bash
curl -s -X POST http://localhost:8080/api/auth/password-reset/confirm \
  -H 'Content-Type: application/json' \
  -d '{"email":"ivy@demo.pawfect.hk","code":"CODE","newPassword":"a-new-password"}'
```

Save Ivy's profile, then upload two small PDFs:

```bash
curl -s -X PUT http://localhost:8080/api/sitter-profile \
  -H 'Content-Type: application/json' \
  -H 'X-Pawfect-Actor: SITTER:ivy' \
  -d '{"districtId":"tai-hang","bio":"I look after dogs and cats in Tai Hang, including overnight stays and midday walks.","skills":["Overnight stays"],"petTypes":["DOG"],"nightlyRate":{"amountMinor":22000,"currency":"HKD"},"radiusKm":5}'

curl -s -X POST http://localhost:8080/api/verification-applications \
  -H 'X-Pawfect-Actor: SITTER:ivy' \
  -F governmentId=@hkid.pdf \
  -F proofOfAddress=@address.pdf
```

On a fresh database Ivy already has a seeded profile and a submitted application, so that last call returns 409 until you use a sitter who has not applied (Tom has an account and no application). Sam reads the queue and approves only after the check:

```bash
curl -s 'http://localhost:8080/api/verification-applications?pending=true' \
  -H 'X-Pawfect-Actor: ADMIN:sam'
```

Replace `{id}` with an id from that list.

```bash
curl -s -X POST http://localhost:8080/api/verification-applications/{id}/start-review \
  -H 'X-Pawfect-Actor: ADMIN:sam'
curl -s -X POST http://localhost:8080/api/verification-applications/{id}/background-check \
  -H 'Content-Type: application/json' -H 'X-Pawfect-Actor: ADMIN:sam' \
  -d '{"method":"MANUAL"}'
curl -s -X POST http://localhost:8080/api/verification-applications/{id}/background-check/result \
  -H 'Content-Type: application/json' -H 'X-Pawfect-Actor: ADMIN:sam' \
  -d '{"passed":true}'
curl -s -X POST http://localhost:8080/api/verification-applications/{id}/approve \
  -H 'X-Pawfect-Actor: ADMIN:sam'
```
