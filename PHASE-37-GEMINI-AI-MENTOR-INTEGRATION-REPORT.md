# SRH CodeVerse — Phase 37: Real Gemini AI Code Mentor Integration

## Result: IMPLEMENTED AND VERIFIED (no live Gemini call performed)

No Git write, PR, merge, deployment, database change, billing change or payment occurred. No API key was requested, displayed or stored.

## 1. Existing architecture
React + Vite frontend using `axiosInstance` (JWT interceptor) → Spring Boot 4 / Java 21 backend with Spring Security, `@PreAuthorize`, `RestClient`, centralized `GlobalExceptionHandler`, and fail-closed secret configuration via environment variables. PR #14 was checked by ancestry: Phase 36 commit `2b5186f` is in `origin/main`, so it is merged; `origin/main` was `df2eae2` at the pre-implementation fetch and the feature branch was 2 commits behind it. No merge was performed.

## 2. Gemini API choice and official documentation
- Official Interactions API (GA, recommended interface): `POST https://generativelanguage.googleapis.com/v1beta/interactions`, `x-goog-api-key` header, `Api-Revision: 2026-05-20`.
- Documented request fields used: `model`, `store: false`, `system_instruction`, `generation_config.max_output_tokens`, `input` as an array of `user_input` / `model_output` text steps.
- Documented response parsing: `steps[].type == "model_output"` → `content[].type == "text"` → `text`; `usage.total_tokens`.
- Sources checked: `https://ai.google.dev/gemini-api/docs/get-started`, `.../interactions/get-started`, `.../text-generation`, `.../pricing`, `.../interactions-overview`, `.../api-versions`.

## 3. Free-tier eligibility checks
- `gemini-3.8-flash` is documented in the official model list, in the Interactions API getting-started example, and in pricing with **Free tier: input/output free of charge**.
- Official pricing confirms free-tier content **may be used to improve Google's products**; paid tier does not. This is reflected verbatim in the UI consent notice.
- No Vertex AI, Google Cloud billing, paid model or paid fallback is used. Model is configurable via `GEMINI_MODEL` but defaults to `gemini-3.8-flash`; no automatic model switching is implemented.
- Actual eligibility for a specific Google account cannot be verified without a key; the app reports `configuration_unavailable` on 401/403/404 instead of silently changing models.

## 4. Backend architecture
New files:
- `config/GeminiMentorConfig.java` — fail-closed env-backed settings.
- `dto/GeminiMentorRequest.java`, `dto/GeminiMentorResponse.java`.
- `exception/GeminiMentorException.java` — typed kind + sanitized public message; handler added to `GlobalExceptionHandler`.
- `service/GeminiApiClient.java` — fixed HTTPS host, key in header only, documented payload, response parsing, status mapping (400 invalid, 401/403/404 config, 429 quota, 5xx provider, timeout).
- `service/GeminiMentorService.java` — validation, action mapping, bounded history/context, per-user and global rate limits, prompt construction.
- `controller/GeminiMentorController.java` — `POST /api/ai/mentor/chat`, `@PreAuthorize("hasAnyRole('STUDENT','TRAINER')")`; no public access (falls under `anyRequest().authenticated()`).

Endpoint contract: `{message, mentorAction, consentAccepted, shareContext, history[], context{...}}` → `{reply, source:"gemini", status:"connected", model, totalTokens}`.

## 5. Frontend integration
- New `api/mentorApi.js` → authenticated `POST /ai/mentor/chat`.
- `AIMentorDrawer.jsx` updated with: Local / Gemini (free tier) mode selector, explicit consent checkbox, separate "include context" checkbox (disabled until consent), status chip (`Connecting`, `Connected · Gemini`, `Free-tier limit reached`, `Configuration unavailable`, `Local guidance`, `Connection problem`), per-message source label (`Gemini` / `Local guidance`), honest success/error states, bounded 8-turn history, and async duplicate-request guard.
- Duplicate-message fix, stable IDs, atomic state handling, Enter/Shift+Enter, Escape/focus restore, black SVG identity, drawer layout and reduced motion all preserved.
- Context from `MentorContext` is only included when both consent and sharing are enabled; no code is sent automatically.

## 6. Security safeguards
- API key only in backend env; never in Vite env, source, bundle, browser storage, URL or logs.
- Fixed host; no user-controlled URL; key in `x-goog-api-key` header only.
- Server-owned system instruction; user/code/result content is explicitly framed as data, and action strings are allow-listed (`explain|hint|debug|complexity|general`).
- Rate limits: 5 requests/user/minute and 30 global/minute (in-memory, single-instance only — documented limitation).
- Limits: message 2000 chars, history 8 turns / 8000 chars, context 6000 chars, output 700 tokens.
- Timeouts: 3s connect / 20s response. No retries on 429/5xx. No raw provider errors or code in logs/responses.

## 7. Privacy and consent notice
Displayed verbatim when Gemini mode is selected:
"Your message and any code or problem context you choose to include will be sent to Google Gemini using its free-tier API. Google may use free-tier submitted content to improve its products. Do not share passwords, API keys, tokens, personal information or confidential code."
Explicit checkbox required before the first real request; unchecking or switching to Local withdraws consent immediately. Declining keeps the full local-guidance experience.

## 8. Quota protections
Bounded history/context/output, per-user and global limits, no automatic retries, no paid fallback, clear 429 mapping to "Free-tier limit reached" with local retry.

## 9. Environment variables (names only; no values)
`GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_ENABLED`, `GEMINI_FREE_TIER_ONLY`, `GEMINI_CONNECT_TIMEOUT_MS`, `GEMINI_RESPONSE_TIMEOUT_MS` plus documented tuning vars. Defaults: `GEMINI_ENABLED=false`, `GEMINI_FREE_TIER_ONLY=true`, `GEMINI_MODEL=gemini-3.8-flash`, no key defaults. Added to `backend/src/main/resources/application.properties` and `backend/.env.example` as placeholders; frontend `.env.example` intentionally has no Gemini variables.

## 10. Tests
- Backend: **109 tests pass** (11 new): auth required, blank/oversized rejection, action allow-list, real response mapping, context gating (not sent without sharing), shared context included, quota mapping without raw details, disabled-provider fail-closed with no client call, payload contract and response parsing.
- Frontend: **84 tests pass** (8 new): consent notice, no API without consent, real API call after consent, consent withdrawal, context not shared without toggle, quota/config mapping, duplicate-request prevention.
- Lint 0 errors / 15 baseline warnings; production build PASS; `git diff --check` exit 0; encoding audit 0 findings.

## 11. Live integration test
**NOT PERFORMED.** No free-tier API key is available in this environment and none was requested. No live request was sent, so no HTTP status, token usage or timestamp can be reported. The optional smoke-test contract is defined as a minimal harmless prompt: `Reply with exactly: SRH GEMINI CONNECTED`, gated on owner confirmation of free-tier key/model eligibility and no billing.

## 12. Deployment requirements
Owner must set the backend Render secrets (names above), keep `GEMINI_ENABLED=false` until ready, use only a free-tier Google AI Studio key for the selected model, deploy backend then frontend, and verify: authenticated `/api/ai/mentor/chat` responds, consent UI appears, and a harmless live smoke test succeeds. Production DB, pricing and Razorpay are unaffected.

## 13. Remaining limitations
1. In-memory rate limits are per-instance; multi-instance Render scaling needs a shared limiter.
2. Stateless history resends text-only model steps; thought/function-call signatures from prior turns are not preserved (documented Gemini requirement for full statefulness). Conversation remains understandable but deep tool-use chains are out of scope.
3. No live Gemini verification (no key); model availability for the owner's account must be confirmed in AI Studio.
4. Free-tier content may be used by Google for product improvement — consent notice is mandatory and cannot be bypassed for real requests.

## Git state
Branch `feature/course-marketplace-phase25`, HEAD `2b5186f39e1b3e22ca8bbddcafd902c0d6ff6329` unchanged; nothing staged or committed. All eight protected files and prior artifacts remain untouched. New evidence screenshot: `PHASE-37-GEMINI-MENTOR-CONSENT.png` (untracked).

**Awaiting authorization before any commit, push, deployment or live smoke test.**
