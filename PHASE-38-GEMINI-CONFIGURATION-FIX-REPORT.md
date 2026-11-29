# SRH CodeVerse — Phase 38: Gemini Configuration Unavailable Fix

## Result: DIAGNOSED, FIXED AND VERIFIED (no live Gemini call, no deployment)

## 1. Exact root cause
Two separate issues produced the reported screenshot:

1. **Backend (expected fail-closed behavior):** `GeminiMentorConfig.isConfigured()` requires `gemini.enabled == true` **and** a non-blank `GEMINI_API_KEY`. The property defaults are `gemini.enabled=${GEMINI_ENABLED:false}` and `gemini.api.key=${GEMINI_API_KEY:}`. The deployed Render service has no Gemini environment variables set (no `render.yaml` or deployment config in the repository), so `statusReason()` was `gemini_disabled` and the chat endpoint correctly returned a 503 `CONFIGURATION` error. `GEMINI_FREE_TIER_ONLY` defaults to `true`, timeout properties are clamped to safe minima, and the model default `gemini-3.8-flash` is current — none of these caused the failure.
2. **Frontend (real defect):** the drawer footer was `useGemini && consentAccepted ? "Gemini free tier is active…" : "No AI service is connected…"`. It ignored the backend status entirely, so after selecting Gemini + consent it falsely claimed an active connection while the backend reported configuration unavailable.

This was verified from source, not inferred from the screenshot. Official docs were rechecked: `gemini-3.8-flash` is GA and free-tier eligible (input/output free of charge); free-tier content may be used to improve Google products.

## 2. Files changed
- `backend/src/main/java/com/srhcodeverse/backend/config/GeminiMentorConfig.java` — added non-sensitive `statusReason()` (`gemini_disabled`, `api_key_missing`, `invalid_configuration`, `configured`).
- `backend/src/main/java/com/srhcodeverse/backend/dto/GeminiMentorStatus.java` — **new** safe status DTO (flags, model, reason; no key value).
- `backend/src/main/java/com/srhcodeverse/backend/controller/GeminiMentorController.java` — added authenticated `GET /api/ai/mentor/status`.
- `backend/src/test/java/com/srhcodeverse/backend/controller/GeminiMentorStatusIntegrationTest.java` — **new** (anonymous rejection, disabled status, no key leakage).
- `backend/src/test/java/com/srhcodeverse/backend/controller/GeminiMentorIntegrationTest.java` — configured-status test.
- `frontend/src/api/mentorApi.js` — added `getMentorStatus()`.
- `frontend/src/components/common/AIMentorDrawer.jsx` — fetches status on open, derives all UI state from it, accurate footer, unavailability banner, no Gemini request when config unavailable.
- `frontend/src/styles/phase32.css` — `.cv-mentor-unavailable` banner styling.
- `frontend/src/components/common/aiMentorGemini.test.jsx` — 3 new status/footer tests plus updated mocks.

## 3. Fixes implemented
- Backend exposes an authenticated, non-secret configuration status endpoint distinguishing disabled / missing key / invalid / configured internally, returning only booleans, model and reason.
- Frontend now shows exactly: `Configuration unavailable`, `Connecting`, `Connected · Gemini`, `Free-tier limit reached`, `Local guidance` — and the footer matches the real state.
- Required message displayed when unavailable: **"Gemini is not configured on this server. Local coding guidance is available."** (banner + footer).
- Gemini sending is suppressed when the backend is unconfigured; Local mode remains fully usable as an honestly labelled local fallback.
- Source labels remain `Gemini` only for real API responses; local replies are labelled `Local guidance`.
- Consent checkbox, context-sharing toggle, rate limits, timeouts, free-tier-only enforcement, authentication and no-paid-fallback rules are unchanged.
- No API key, token or secret is exposed in status responses, logs or UI.

## 4. Render configuration guide (owner action — names only, no values)
Set these as Render backend environment variables (not in Git, not in frontend/Vite, not in chat):
- `GEMINI_API_KEY` — a free-tier Google AI Studio key.
- `GEMINI_ENABLED` — must be `true` to activate.
- `GEMINI_MODEL` — `gemini-3.8-flash` (current, free-tier eligible per official docs).
- `GEMINI_FREE_TIER_ONLY` — keep `true`.
- `GEMINI_CONNECT_TIMEOUT_MS` / `GEMINI_RESPONSE_TIMEOUT_MS` — optional, defaults 3000 / 20000.

Steps: confirm the key belongs to a free-tier AI Studio project with `gemini-3.8-flash` access and **billing not enabled** → set variables in Render → redeploy backend → open the mentor and confirm status `Connected · Gemini` → optionally run the harmless smoke prompt `Reply with exactly: SRH GEMINI CONNECTED`. No paid model or Vertex fallback exists. `backend/.env.example` contains placeholders only.

## 5. Tests and results
| Check | Result |
|---|---|
| Backend tests | **112 pass** (5 new: status auth, disabled status, no key leak, configured status, existing suites) |
| Frontend tests | **87 pass** (3 new status/footer tests) |
| Frontend lint | **0 errors; 15 baseline warnings** |
| Production build | **PASS** |
| `git diff --check` | exit 0 |
| Encoding audit | 0 findings |
| Browser (mock unconfigured backend) | Status chip `Configuration unavailable`; banner and footer show the exact required message; no "Gemini free tier is active"; no API call made |

Evidence: `PHASE-38-CONFIG-UNAVAILABLE.png` (untracked).

## 6. Connectivity verification
**Actual Gemini connectivity was NOT verified** — no authorized key was available and none was requested. Only mocked provider responses were used. The deployed backend status endpoint will report the real state once Render variables are set.

## 7. Remaining deployment steps
Owner configures the five Render variables above, redeploys the backend, verifies `/api/ai/mentor/status` (authenticated) reports `configured: true`, then optionally performs the gated harmless live smoke test. Frontend deploy is required to pick up the corrected UI. No deployment was performed in this phase.

## 8. Git state
Branch `feature/course-marketplace-phase25`, HEAD `3523649e372381cc83dc90c7e1b3c519a55703c5` unchanged. Nothing staged or committed; no push, PR, merge, deployment, DB, billing, env or payment change. All eight protected files and prior artifacts untouched.

**Awaiting authorization before any commit, push, deployment or live test.**
