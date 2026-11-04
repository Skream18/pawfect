# Authentication module (`hk.pawfect.auth`)

Real sign-in for Pawfect: Spring Security with stateless JWTs, email one-time codes sent through SendGrid, and Google sign-in (OAuth2/OpenID Connect).
It follows the rules in the group report (§2.4.1, §3.1.1–3.1.2): a person picks **OWNER** or **SITTER** once at sign-up and the role never changes, admins are never created through sign-up, and one email belongs to one account.

## What it adds

| Flow | Calls |
| --- | --- |
| **Create account** | `POST /api/auth/otp/request` `{"email","purpose":"REGISTER","role":"OWNER"\|"SITTER"}` → code emailed → `POST /api/auth/otp/verify` `{"email","purpose":"REGISTER","code"}` → `{ticket}` → `POST /api/auth/register` `{"ticket","name","password"}` → signed in |
| **Log in** | `POST /api/auth/login` `{"email","password"}` → signed in (no code) |
| **Forgot password** | `POST /api/auth/otp/request` `{"email","purpose":"RESET_PASSWORD"}` → code emailed → `POST /api/auth/otp/verify` `{"email","purpose":"RESET_PASSWORD","code"}` → `{ticket}` → `POST /api/auth/password/reset` `{"ticket","password"}` → signed in |
| **Google** | Browser opens `GET /api/auth/oauth2/authorize/google?role=OWNER\|SITTER` and comes back with the token |

"Signed in" responses are `{accessToken, tokenType: "Bearer", expiresIn, expiresAt, user}`. Other endpoints: `GET /api/auth/me` (needs the token), `PATCH /api/auth/me` `{"name"}`, `GET /api/auth/providers`. `POST /api/auth/otp/request` also resends a code.

**The token.** HS256-signed JWT: `sub` = user id, `role` = OWNER/SITTER/ADMIN, plus `email`, `name`, `iss`, `aud`, `iat`, `nbf`, `exp`, `jti`. It lasts 60 minutes by default (`JWT_ACCESS_TOKEN_TTL`).

**Passwords** are stored only as BCrypt hashes (`pawfect.auth.password.bcrypt-strength`, default 12): at least 8 characters, at most 72 bytes. After 5 wrong passwords in a row, password login is locked for 15 minutes (`max-failed-attempts`, `lock-duration`); resetting the password unlocks it. Unknown email and wrong password get the same `BAD_CREDENTIALS` answer, and take about the same time.

**Codes**: 6 digits, valid 10 minutes, 5 wrong tries, 30 seconds before a new code, at most 5 per email per hour. A correct code gives a ticket that works **once**, for 30 minutes (`pawfect.auth.password.ticket-ttl`). Only HMACs of codes and tickets are stored. A reset request for an email with no account gets the same answer and no email.

**Errors** use the API's problem format plus a `code`: `INVALID_EMAIL`, `EMAIL_TAKEN`, `EMAIL_TAKEN_OTHER_ROLE`, `ROLE_NOT_ALLOWED`, `NO_CODE`, `BAD_CODE` (with `attemptsRemaining`), `CODE_EXPIRED`, `TOO_MANY_TRIES`, `RESEND_TOO_SOON` (with `resendAt` and `Retry-After`), `TOO_MANY_CODES`, `BAD_TICKET`, `NAME_REQUIRED`, `WEAK_PASSWORD`, `BAD_CREDENTIALS`, `ACCOUNT_LOCKED` (with `Retry-After`), `EMAIL_DELIVERY_FAILED`, `ACCOUNT_DISABLED`, `VALIDATION_FAILED`, `UNAUTHENTICATED`, `INVALID_TOKEN`.

## How it fits the existing API (nothing existing changes)

The current controllers read the caller from the dev header `X-Pawfect-Actor: ROLE:userId`. The module doesn't touch them:

- `pawfect.auth.enforce-jwt=false` (default): everything works exactly as before. When a request **also** carries a valid Bearer token, the token's `ROLE:sub` replaces whatever `X-Pawfect-Actor` the client sent (see `JwtActorBridgeFilter`).
- `pawfect.auth.enforce-jwt=true` (`PAWFECT_AUTH_ENFORCE_JWT=true`): every `/api/**` call except the sign-in endpoints needs a valid token, and any client-supplied `X-Pawfect-Actor` is ignored. Switch this on once the frontend sends tokens.

## Configuration

All settings live under `pawfect.auth` in `application.yml`, read from environment variables (or `backend/.env`, which `spring-dotenv` loads). With none set, the app still starts: codes go to the log, the JWT key is random for that process, and Google is off.

| Variable | Needed for | Example / default |
| --- | --- | --- |
| `JWT_SECRET` | **Every real environment.** Base64, at least 32 bytes. | `openssl rand -base64 48` |
| `PAWFECT_MAIL_PROVIDER` | `sendgrid` to really send email (default `log`, local only) | `sendgrid` |
| `SENDGRID_API_KEY` | SendGrid | `SG.xxxx` (Mail Send permission only) |
| `MAIL_FROM_ADDRESS` / `MAIL_FROM_NAME` | SendGrid: a verified sender | `no-reply@pawfect.hk` / `Pawfect` |
| `SENDGRID_OTP_TEMPLATE_ID` | Optional dynamic template; receives `{{code}}`, `{{minutes}}`, `{{purpose}}`, `{{subject}}` | `d-…` |
| `SENDGRID_SANDBOX_MODE` | Optional: SendGrid accepts but doesn't deliver | `false` |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | Google sign-in (both, or it stays off) | from Google Cloud Console |
| `GOOGLE_REDIRECT_URI` | Optional. Set it explicitly behind a proxy or load balancer | `https://app.pawfect.hk/api/auth/oauth2/callback/google` |
| `GOOGLE_STATE_COOKIE_SECURE` | `false` only for plain-http local development | `true` |
| `FRONTEND_OAUTH2_CALLBACK_URL` | Where the browser lands after Google | `http://localhost:5173/auth/callback` |
| `CORS_ALLOWED_ORIGINS` | Browser origins allowed to call the API directly (comma-separated). The Vite proxy doesn't need any | `http://localhost:5173` |
| `PAWFECT_AUTH_ENFORCE_JWT` | Require tokens on `/api/**` | `false` |

Example `backend/.env` additions:

```dotenv
JWT_SECRET=<output of: openssl rand -base64 48>
PAWFECT_MAIL_PROVIDER=sendgrid
SENDGRID_API_KEY=SG.xxxxxxxx
MAIL_FROM_ADDRESS=no-reply@pawfect.hk
GOOGLE_CLIENT_ID=xxxxxxxx.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=GOCSPX-xxxxxxxx
GOOGLE_REDIRECT_URI=http://localhost:5173/api/auth/oauth2/callback/google
GOOGLE_STATE_COOKIE_SECURE=false
```

### SendGrid setup

1. In SendGrid, verify the sender: **Settings → Sender Authentication** (Single Sender for testing, Domain Authentication for production).
2. Create an API key with **Mail Send** access only: **Settings → API Keys**.
3. Set `PAWFECT_MAIL_PROVIDER=sendgrid`, `SENDGRID_API_KEY` and `MAIL_FROM_ADDRESS`. The app refuses to start if the provider is `sendgrid` and the key is empty.

### Google setup

1. Google Cloud Console → **APIs & Services → OAuth consent screen**: configure it with the `openid`, `email` and `profile` scopes.
2. **Credentials → Create credentials → OAuth client ID → Web application.**
3. Add an **Authorized redirect URI** that exactly matches what the backend uses:
   - local, through the Vite proxy: `http://localhost:5173/api/auth/oauth2/callback/google`
   - production: `https://<your-domain>/api/auth/oauth2/callback/google`
4. Set `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, and `GOOGLE_REDIRECT_URI` to that same URI.

The OAuth2 handshake state lives in a short-lived, HMAC-signed, HttpOnly cookie (path `/api/auth/oauth2`), not an HTTP session, so any backend instance can finish the login.

## Frontend

The website uses this module when `frontend/.env.local` contains `VITE_AUTH_BACKEND=true` (`frontend/src/auth/httpAuth.ts`); otherwise it keeps the in-browser mock. Screens: sign-up (email → code → name and password), log-in (email and password, with "Forgot password?"), and `/forgot-password` (email → code → new password).

For Google, the button opens `/api/auth/oauth2/authorize/google?role=SITTER` (leave out `role` when logging in) and comes back to `/auth/callback#access_token=…` or `#error=CODE`.

## Admin accounts

Admins never sign up. Create one directly in the database. They then use "Forgot password?" once to choose a password:

```sql
INSERT INTO auth_user_accounts (id, email, display_name, role, email_verified, enabled, created_at, version)
VALUES ('usr_admin_sam', 'sam@pawfect.hk', 'Sam', 'ADMIN', true, true, now(), 0);
```

## Database

Hibernate (`ddl-auto: update`) creates two tables: `auth_user_accounts` and `auth_otp_challenges`, and adds new columns to them as the module grows. An hourly job deletes codes older than 24 hours.

**Upgrading from the first version** (passwordless codes): run `DROP TABLE IF EXISTS auth_otp_challenges;` once. It only holds temporary codes; Hibernate recreates it. Existing accounts keep working and can set a password with "Forgot password?".

## Production notes

- Set `JWT_SECRET` and make it the same on every instance. Rotating it signs everyone out.
- Tokens can't be revoked before they expire, because the server keeps no session. Keep the lifetime short. If revocation is needed later, add refresh tokens or a token deny-list.
- The per-email and per-account limits stop guessing codes and passwords. Also put an IP-based rate limit on `/api/auth/otp/**`, `/api/auth/login` and `/api/auth/password/**` at the gateway or load balancer.
- Use `PAWFECT_MAIL_PROVIDER=log` only on your own machine: it writes codes to the log.
