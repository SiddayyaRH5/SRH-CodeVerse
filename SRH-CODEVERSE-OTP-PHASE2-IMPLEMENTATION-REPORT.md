# SRH CodeVerse — Phase 2 Email OTP Backend Implementation

**Scope:** Backend only. No frontend, deployment, environment-value, database-production or git changes.
**Baseline:** `99b968b5868d13b7c91931923384973ad3686257`
**Status:** Implemented, tested locally; **no commit, push or deployment performed**.

---

## 1. Architecture and files changed

### Created (main source)
- `backend/src/main/java/com/srhcodeverse/backend/config/OtpProperties.java` — non-secret OTP policy binding (`otp.*`).
- `backend/src/main/java/com/srhcodeverse/backend/entity/OtpChallenge.java` — MySQL-backed challenge entity; stores **HMAC digest only**, purpose, email, attempts, send count, timestamps and pending registration payload (username + BCrypt password hash).
- `backend/src/main/java/com/srhcodeverse/backend/repository/OtpChallengeRepository.java` — pessimistic-lock active lookup, active list, hourly count.
- `backend/src/main/java/com/srhcodeverse/backend/exception/OtpException.java` — sanitized error type with HTTP status.
- DTOs: `OtpActivityRequest`, `OtpVerifyRequest`, `RecoveryCompleteRequest`, `OtpRequestResponse` (no OTP field in any response).
- `backend/src/main/java/com/srhcodeverse/backend/service/OtpEmailSender.java` + `UnconfiguredOtpEmailSender.java` — transport abstraction and fail-closed default.
- `backend/src/main/java/com/srhcodeverse/backend/service/BrevoOtpEmailSender.java` — Brevo free-tier REST transport using `RestClient`; no new paid dependency and no new mail library.
- `backend/src/main/java/com/srhcodeverse/backend/service/OtpService.java` — code generation, HMAC hashing, challenge lifecycle, rate limits, atomic consumption, registration creation and password recovery.
- `backend/src/main/java/com/srhcodeverse/backend/controller/OtpController.java` — verification, resend and recovery endpoints.
- `backend/src/main/resources/schema/otp-verification.sql` — additive migration (not applied).

### Modified
- `AuthController.java` — `POST /api/auth/register` now returns `202 Accepted` with an OTP-request response; **login/OAuth endpoints unchanged**.
- `AuthService.java` — registration delegates to `OtpService`; `login()` still uses `AuthenticationManager` + username/password only.
- `User.java` — added `token_version` (default 0) for compatible JWT invalidation after password recovery.
- `JwtUtil.java` — added 3-arg `generateToken(username, role, tokenVersion)` and `extractTokenVersion`; 2-arg overload preserved for all existing callers/tests.
- `JwtAuthFilter.java` — rejects a JWT whose `ver` claim is older than the user's `token_version`.
- `OAuthCodeService.java` — issues OAuth JWTs with the user's current token version.
- `GlobalExceptionHandler.java` — maps `OtpException` to safe `ApiError`.
- `application.properties`, `backend/.env.example` — configuration placeholders only.

### Tests created
- `OtpRegistrationIntegrationTest` (9 tests)
- `OtpRecoveryIntegrationTest` (6 tests)
- `OtpRateLimitIntegrationTest` (1 test)

---

## 2. Database migration (created, NOT applied)
`backend/src/main/resources/schema/otp-verification.sql`:
- `CREATE TABLE otp_challenges` with indexes `(email, purpose, consumed_at)` and `(expires_at)`.
- Generated `active_flag` + unique key `uq_otp_active (email, purpose, active_flag)` so only one active challenge exists per email/purpose; consumed/invalidated rows are excluded.
- `ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0` — existing users keep version 0 and their current tokens remain valid.
- No production database was contacted. Hibernate `ddl-auto=update` is not relied on for production; the SQL must be applied once by the owner.

---

## 3. New endpoint contracts

All are under `/api/auth` and permitted by the existing `permitAll("/api/auth/**")` rule.

### `POST /api/auth/register` (changed)
Request: `{ "username": "...", "email": "...", "password": "..." }`
Response `202`:
```json
{ "message": "We sent a verification code to your email address.", "expiresInSeconds": 300 }
```
No account is created, no JWT is returned. Duplicate username/email → `409`; validation → `400`; OTP not configured → `503`.

### `POST /api/auth/otp/verify`
Request: `{ "email": "...", "otp": "123456" }`
Response `200`: existing `AuthResponse` shape `{ "token", "username", "role" }` with role `STUDENT`.
Errors: `400` invalid/expired/consumed/no active challenge, `409` duplicate account created concurrently.

### `POST /api/auth/otp/resend`
Request: `{ "email": "..." }` → `202` same OTP-request response. `429` on cooldown or hourly limit.

### `POST /api/auth/recovery/initiate`
Request: `{ "email": "..." }` → `202`
```json
{ "message": "If an account exists for that email, a recovery code has been sent.", "expiresInSeconds": 300 }
```
Identical response for unknown/ineligible emails; no email is sent in that case.

### `POST /api/auth/recovery/resend`
Request: `{ "email": "..." }` → same generic `202`; `429` on rate limit.

### `POST /api/auth/recovery/complete`
Request: `{ "email": "...", "otp": "123456", "newPassword": "..." }` → `200`
```json
{ "message": "Your password has been updated. Please sign in with your new password.", "expiresInSeconds": 0 }
```
The user then signs in normally. No JWT is issued by this endpoint.

Errors use the existing `ApiError` shape: `{ "success": false, "message": "...", "timestamp": "..." }`. No OTP, hash, SQL detail or account-existence hint is returned.

---

## 4. Registration OTP workflow
1. Register validates fields; duplicates rejected.
2. Password is BCrypt-hashed immediately; hash is stored in the pending challenge (never plaintext).
3. A single active `REGISTRATION` challenge is created (previous one invalidated on resend).
4. Brevo sends a branded email with a six-digit code and expiry minutes.
5. Verification acquires an app-level key lock and a pessimistic DB lock, checks purpose/expiry/attempts, compares HMAC digests, consumes the challenge, then creates the `STUDENT` account and returns the normal `AuthResponse`.
6. A pending registration is only a challenge row — it has no user record, no role and cannot authenticate.

Existing users are untouched; no account is deleted, deactivated or mass-marked verified.

## 5. Password recovery workflow
1. `initiate` looks up the account by normalized email; eligible accounts get a `PASSWORD_RECOVERY` challenge; response is always generic.
2. `complete` verifies and atomically consumes the OTP, BCrypt-hashes the new password, increments `token_version` (invalidating that user's older JWTs), and invalidates all other outstanding challenges for that email.
3. The user signs in through the unchanged normal login endpoint.

## 6. OTP security policy
- `SecureRandom` six-digit codes; server-side expiry (300s default); max 5 attempts; 60s resend cooldown; max 5 sends/hour per email+purpose.
- HMAC-SHA256 with `OTP_HMAC_SECRET`; only hex digests stored; raw codes never stored, returned or logged.
- Purpose + normalized email binding; registration OTP cannot authorize recovery and vice versa.
- One active challenge enforced by a DB generated-column unique index; pessimistic locking + app key lock prevent concurrent verification/resend races.
- Invalid attempts and cooldown/rate-limit outcomes persist because expected `OtpException` failures are configured as `noRollbackFor` on OTP service transactions.
- Email delivery failure invalidates the unsent challenge and returns a generic error.

---

## 7. Environment variables (names only; no values)
Required when enabling OTP:
`OTP_ENABLED`, `OTP_LENGTH`, `OTP_EXPIRY_SECONDS`, `OTP_MAX_ATTEMPTS`, `OTP_RESEND_COOLDOWN_SECONDS`, `OTP_MAX_SENDS_PER_HOUR`, `OTP_APP_NAME`, `OTP_HMAC_SECRET`, `BREVO_API_KEY`, `MAIL_FROM_EMAIL`, `MAIL_FROM_NAME`.
Defaults are fail-closed: `OTP_ENABLED=false` and blank HMAC key/API key make OTP endpoints return `503`. Brevo sender must be verified in Brevo before real delivery.

Local configuration: copy `backend/.env.example`, fill placeholders outside git, export to Spring Boot (Render dashboard in production). Do not commit real credentials.

---

## 8. Tests actually executed
Command: `cd backend && .\mvnw.cmd -B -ntp -s settings.xml test`

Result: **153 tests, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS** (137 pre-existing + 16 new OTP tests).
Command: `.\mvnw.cmd -B -ntp -s settings.xml -DskipTests package` → **BUILD SUCCESS** (jar created).

Coverage observed:
- Registration: request/no activation/no token, correct OTP, incorrect OTP, expired OTP, max attempts, resend cooldown, hourly limit, OTP reuse, duplicate email/username, concurrent verification.
- Recovery: generic unknown-email response, correct OTP, incorrect/expired OTP, reuse, BCrypt new hash, old password rejected, token-version invalidation of old JWT, normal login without OTP.
- Regression: all pre-existing auth/OAuth/role/payment/mentor/course tests remained green.

`git diff --check` exit 0 after EOL normalization; secret scan of candidate files found no keys/credentials (only the existing `.env.example` placeholder pattern).

---

## 9. Known limitations / deferred work
- Frontend is intentionally unchanged in this phase; current registration UI still expects a token from `/api/auth/register` and will need Phase 7 OTP screens/adapters.
- OAuth/Google/GitHub account linking is unchanged; OAuth-only users may have empty password hashes and recovery intentionally does not enable password login for them.
- Token invalidation uses a version claim; tokens issued before `token_version` existed are treated as version 0 and remain valid, which is required to avoid breaking existing sessions.
- Real Brevo delivery was **not** tested (no authorized API key/sender). Tests used a mocked `OtpEmailSender`.
- `otp.hmac-secret` rotation invalidates all outstanding challenges; no multi-instance shared app-lock exists, but the DB unique index + pessimistic lock provide cross-instance safety.
- No production migration, environment change, commit, push or deployment was performed.

## 10. Preservation confirmation
Normal login (`POST /api/auth/login`), `AuthenticationManager`, BCrypt, JJWT filter, OAuth exchange, roles, protected endpoints, users and all unrelated CodeVerse functionality remain intact. SRH CinePass and the frontend were not modified.
