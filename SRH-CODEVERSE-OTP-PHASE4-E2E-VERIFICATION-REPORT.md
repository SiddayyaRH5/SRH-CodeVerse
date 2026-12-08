# SRH CodeVerse — Phase 4 OTP End-to-End Verification (Verification Only)

**Baseline:** `99b968b5868d13b7c91931923384973ad3686257`
**Scope:** Read-only verification of local Phase 2 backend + Phase 3 frontend code. No implementation, commit, push, deployment, migration application, production DB access, env change or CinePass work was performed.

---

## 1. Environment and test setup
- OS: Windows; backend Java 21 / Spring Boot; frontend React 19 + Vite.
- Backend tests: `@SpringBootTest` + MockMvc with **H2 in-memory** databases and `MockitoBean OtpEmailSender` (no real email).
- Frontend tests: Vitest/jsdom with mocked `otpApi`/`authApi` modules; no real network.
- Browser checks: existing Phase 3 headless-Chrome evidence used a **local mock backend** on `http://127.0.0.1:8098/api` (202/200 canned responses), not the real Spring Boot server.
- Real MySQL/Aiven: **not contacted**. Real Brevo delivery: **not tested** (no authorized credentials).

Verified classification is used below: **Verified** (command/source evidence), **Partially verified** (source + tests but not live production), **Not verified** (requires credentials/infrastructure).

---

## 2. Backend/API contract inspection (Verified)
Sources inspected: `AuthController`, `OtpController`, `OtpService`, `OtpChallenge`, `OtpChallengeRepository`, `OtpProperties`, `OtpException`, `GlobalExceptionHandler`, `SecurityConfig`, `JwtUtil`, `JwtAuthFilter`, `AuthService`, `OAuthCodeService`, all OTP DTOs, `application.properties`, `.env.example`, migration `schema/otp-verification.sql`.

Confirmed contracts:
| Endpoint | Request | Success | Errors |
|---|---|---|---|
| `POST /api/auth/register` | `{username,email,password}` | `202` `{message,expiresInSeconds}` | 400 validation, 409 duplicate, 503 not configured/delivery |
| `POST /api/auth/otp/verify` | `{email,otp}` | `200` `{token,username,role}` | 400 invalid/expired/consumed, 409 concurrent duplicate, 429 attempts |
| `POST /api/auth/otp/resend` | `{email}` | `202` `{message,expiresInSeconds}` | 429 cooldown/hourly, 503 |
| `POST /api/auth/recovery/initiate` | `{email}` | `202` generic `{message,expiresInSeconds}` | 400 invalid email, 503 |
| `POST /api/auth/recovery/resend` | `{email}` | `202` generic | 429/503 |
| `POST /api/auth/recovery/complete` | `{email,otp,newPassword}` | `200` `{message,expiresInSeconds:0}` | 400/429/503 |

Errors use `ApiError {success:false,message,timestamp}`. `/api/auth/**` is `permitAll`; CORS configured. No response DTO contains an OTP field.

---

## 3. Registration verification (Verified in H2/MockMvc tests)

| Case | Result | Evidence |
|---|---|---|
| Valid registration request returns 202 challenge response | PASS | `registrationSendsOtpButDoesNotActivateAccountOrIssueToken` |
| No user/JWT before verification | PASS | test asserts user table empty and `$.token` absent |
| Challenge persisted in database | PASS | test asserts `OtpChallengeRepository.findByEmailAndConsumedAtIsNull` non-empty |
| Invalid OTP | PASS | `incorrectOtpDoesNotCreateAccount` |
| Expired OTP | PASS | `expiredOtpIsRejected` |
| Valid OTP creates exactly one `STUDENT` account and returns `AuthResponse` | PASS | `correctOtpCreatesStudentAccountAndReturnsJwt` |
| Max 5 verification attempts | PASS | `maximumAttemptsAreEnforced` |
| 60s resend cooldown | PASS | `resendCooldownIsEnforced` |
| Duplicate email/username | PASS | `duplicateEmailAndUsernameAreRejectedBeforeOtp` |
| Single-use OTP / no replay | PASS | `successfulOtpCannotBeReused` |
| Concurrent verification cannot create duplicate accounts | PASS | `concurrentVerificationCreatesOnlyOneAccount` |
| Frontend 202 handling, no early login | PASS | `registerOtp.test.jsx` |
| Frontend stores session only after verification and redirects | PASS | storage keys asserted; `/dashboard` redirect asserted |

Six-digit generation is code-verified (`SecureRandom`, `10^length` bound, zero-padded), not observed in output because OTPs are deliberately never exposed in responses or logs.

---

## 4. OTP limits and security (Verified by source + tests)
- HMAC-SHA256: `OtpService.hash()` uses `Mac("HmacSHA256")` with `OTP_HMAC_SECRET`; only hex digest persisted in `code_hash` (source verified).
- No plaintext OTP in DB/API/logs: no OTP field in DTOs; grep found no log/System.out in OTP classes; tests capture the code only from the mocked sender.
- Attempts, expiry, cooldown and hourly send cap enforced server-side (tests listed above; `hourlySendLimitIsEnforcedAcrossResends` PASS).
- Atomic consumption: pessimistic DB lock + application key lock; successful/expected-failure state persists via `noRollbackFor = OtpException.class`.
- Account enumeration: `unknownEmailReturnsSameGenericResponseAndSendsNothing` PASS; response identical for known/unknown emails.
- Cross-application isolation: CodeVerse namespaces/secret are distinct from CinePass; CinePass not touched.
- Multi-instance concurrency is **partially verified**: DB unique index + pessimistic lock are designed for it, but only single-JVM H2 tests ran locally; MySQL production uniqueness requires the migration to be applied.

---

## 5. Password recovery (Verified in H2/MockMvc tests)
| Case | Result | Evidence |
|---|---|---|
| Existing account initiation sends OTP via mock sender | PASS | `correctOtpChangesPasswordWithBcryptAndInvalidatesOldPassword` |
| Nonexistent account gets identical generic response, no email | PASS | `unknownEmailReturnsSameGenericResponseAndSendsNothing` |
| Invalid / expired OTP rejected | PASS | `incorrectAndExpiredRecoveryOtpAreRejected` |
| Reused OTP rejected; outstanding challenges invalidated | PASS | `recoveryOtpCannotBeReusedAndOutstandingChallengesAreInvalidated` |
| New password BCrypt-hashed; old password rejected; new password logs in | PASS | same test as first row |
| `token_version` invalidates old JWT | PASS | `passwordChangeInvalidatesPreviouslyIssuedJwt` |
| Frontend generic response, confirmation mismatch, success redirect | PASS | `ForgotPassword.test.jsx` (7 tests) |

No real user account or production data was changed.

---

## 6. Existing authentication regression (Verified)
- Backend `normalLoginWorksWithoutOtp` PASS; all 153 backend tests pass, including OAuth exchange, JWT filter, role-protected endpoints, payments and mentor suites.
- Frontend `authRegression.test.js`: login posts only `/auth/login` with username/password; no OTP endpoint called. Existing `authApi.test.js` OAuth URL tests pass.
- Storage keys `srhcodeverse_token`, `srhcodeverse_username`, `srhcodeverse_role` remain the only auth keys used (`AuthContext` unchanged).
- Protected routes, role redirects and nav permissions remain covered by existing route tests; no OTP requirement added to login.

---

## 7. Frontend browser verification (Partially verified — mock backend only)
Existing Phase 3 screenshots and probe (reused; no source changed since):
- `PHASE-3-REGISTRATION-OTP.png` (1440×900), `PHASE-3-REGISTRATION-OTP-MOBILE.png` (390×844)
- `PHASE-3-RECOVERY-OTP.png`, `PHASE-3-RECOVERY-PASSWORD.png`
Probe results: six OTP inputs present; no horizontal overflow at 1440px or 390px; no token in storage before verification; password step reached after OTP. Component tests cover paste, Backspace, auto-advance, numeric filtering, loading/disabled states and countdown. **Real backend browser E2E was not possible** because no local MySQL/Aiven credentials or standalone H2 runtime profile are configured.

---

## 8. Database and email configuration review
- Migration file: `backend/src/main/resources/schema/otp-verification.sql` — additive `CREATE TABLE otp_challenges`, indexes, generated `active_flag` unique key, `users.token_version INT DEFAULT 0`.
- Local/test schema: created from JPA entities by `spring.jpa.hibernate.ddl-auto=update` against H2; the SQL migration was **not applied** to H2 or MySQL. Entity fields match migration columns (except generated `active_flag`, intentionally DB-only).
- Existing-user safety: `token_version DEFAULT 0` keeps existing JWTs valid (2-arg `generateToken` also defaults to version 0); no users deleted, passwords reset or accounts deactivated.
- Required env names: `OTP_ENABLED`, `OTP_LENGTH`, `OTP_EXPIRY_SECONDS`, `OTP_MAX_ATTEMPTS`, `OTP_RESEND_COOLDOWN_SECONDS`, `OTP_MAX_SENDS_PER_HOUR`, `OTP_APP_NAME`, `OTP_HMAC_SECRET`, `BREVO_API_KEY`, `MAIL_FROM_EMAIL`, `MAIL_FROM_NAME`.
- Fail-closed: `OTP_ENABLED=false` or blank `OTP_HMAC_SECRET` → 503; Brevo sender conditional on `brevo.api-key`, otherwise `UnconfiguredOtpEmailSender` throws 503. **Actual Brevo delivery: NOT VERIFIED** — no authorized key/sender test was performed.

---

## 9. Commands executed and actual results
| Command | Outcome |
|---|---|
| `cd backend && .\mvnw.cmd -B -ntp -s settings.xml test` | **153 tests, 0 failures, 0 errors — BUILD SUCCESS** |
| `cd backend && .\mvnw.cmd -B -ntp -s settings.xml -DskipTests package` | **BUILD SUCCESS** (jar produced) |
| `cd frontend && npm test` | **123 tests / 21 files passed** |
| `cd frontend && npm run lint` | **0 errors** / 15 baseline warnings |
| `cd frontend && npm run build` | **PASS** (2.13s) |
| `git diff --check` | exit 0 |
| Encoding audit (OTP source files) | 0 findings |
| Secret scan (OTP source/config) | 0 key/credential matches |

---

## 10. Bugs, risks and recommended fixes
1. **Frontend resend countdown is hard-coded to 60s** while backend cooldown is configurable (`OTP_RESEND_COOLDOWN_SECONDS`). Changing the env value diverges UI/backend; derive countdown from a config response or keep values synchronized.
2. **Expected-failure persistence**: `noRollbackFor = OtpException.class` intentionally persists consumed challenges on conflict/delivery failure. This is fail-closed but means a failed email send burns the code; user must resend. Acceptable, documented.
3. **Multi-instance lock**: app-level `ReentrantLock` is per JVM; MySQL generated-column unique key + pessimistic lock handle cross-instance safety only after the migration is applied. Verify on MySQL staging before deploy.
4. **Datetime/timezone**: `Instant` mapped to `DATETIME(6)` on Aiven MySQL should be validated in staging for timezone consistency.
5. **Static subtitle** above OTP stage remains cosmetic.
6. **Migration not applied**; no production env values configured; no live email test.

## 11. Explicit status summary
- **Verified:** API contracts, backend challenge persistence (H2), registration flow, recovery flow, rate limits, single-use/attempt/expiry handling, HMAC-only storage, no OTP logging/leakage, generic recovery response, normal login/OAuth/role regressions, frontend unit/integration tests, lint/build/diff/encoding/secret checks.
- **Partially verified:** browser UI with mock backend; multi-instance concurrency design; schema/entity match without applying MySQL migration.
- **Not verified:** real Brevo delivery, real MySQL/Aiven migration, standalone real-backend browser E2E, production deployment/environment, Render/Vercel behavior.

No commit, push, deploy, production DB access, credential configuration or SRH CinePass change occurred. Awaiting owner review before any further phase.
