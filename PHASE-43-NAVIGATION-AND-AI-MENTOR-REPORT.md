# SRH CodeVerse — Phase 43: Navigation Optimization & Always-Available AI Mentor

**Baseline:** `722de85c013b74877374999cab7b80e2dcee3d65`
**Status:** Implemented and verified locally. **No commit, push, deployment, secret, billing, database or environment change made.**

---

## PART A — Homepage navigation redesign

### Changes
`frontend/src/components/layout/Navbar.jsx` was rewritten as a compact, single-row desktop navigation while preserving every route and function.

| Area | Before | After |
|---|---|---|
| Desktop | 10 links in one row (`hidden xl:flex`, gap-4) | 4 primary links + **More** dropdown (`hidden lg:flex`, gap-1) |
| Primary | Home, Courses, Practice, Live Arena, + 6 more | Home, Courses, Practice, Live Arena |
| More dropdown | — | Interview Arena, Learning Path, Analytics, Roadmap, Certificates, Leaderboard (icons + hover/active states) |
| Tablet | all links until `xl` | primary links from `lg`; hamburger from `lg` down |
| Mobile | flat hamburger list | hamburger with grouped **Explore** / **More** sections and a scrollable panel |
| Utilities | logo, search, theme, bell, profile | all preserved; search now `hidden xl:flex` on desktop and inside the mobile panel |

- Branding unchanged (dark navy / violet / cyan, existing logo).
- Navigation text uses `text-sm` (14px) — no tiny text.
- Active route highlighting: primary link gets `.active`; More trigger and its active child also highlight.
- Keyboard: Escape closes dropdowns and restores focus; dropdown items are focusable with visible focus rings; `aria-haspopup`, `aria-expanded`, `role="menu"`, `role="menuitem"` are set.
- Role behaviour preserved: trainer/student dashboard link, Workspaces, My Submissions, Notifications, Analytics and Settings remain in the profile menu and mobile menu.
- CSS added in `frontend/src/styles/phase32.css`: `.cv-nav-more-trigger`, `.cv-nav-more-menu`, `.cv-nav-more-item`, `.cv-mobile-nav-heading`, focus-visible rings, reduced-motion support.

### Screenshots
- Before: `PHASE-39-UI-DESKTOP.png`, `PHASE-39-UI-MOBILE.png` (10-link bar).
- After: `PHASE-43-NAV-DESKTOP.png` (1440×900), `PHASE-43-NAV-MOBILE.png` (390×844).

### Verified navigation evidence (headless Chrome)
| Viewport | Primary links | More dropdown | Mobile links | Overflow | Min font |
|---|---:|---|---|---:|---:|
| 1920×1080 | 4 | 6 items | — | none | 13px |
| 1440×900 | 4 | 6 items | — | none | 13px |
| 1024×768 | 4 | 6 items | — | none | 13px |
| 768×1024 | 4 | — | 13 | none | 13px |
| 390×844 | 4 | — | 13 | none | 13px |
| 360×800 | 4 | — | 13 | none | 13px |

Interaction probe: Enter opens More, Escape closes it, all six More links navigate to their exact paths, active state follows the route, and the mobile hamburger opens/closes and navigates to `/interview-arena`. Initial probe failures on three pages were traced to incomplete **mock** response shapes (`categories.find is not a function`, `catalog.items undefined`); after aligning the mock payloads with the real backend DTOs, all six routes rendered successfully. No application source change was needed for those artifacts.

---

## PART B — Always-available hybrid AI Mentor

### 1. Built-in FAQ engine (works with zero configuration)
New `MentorFaqService.java` — **44 curated entries** with keyword indexes, category labels and explanations/examples:

| Category | Entries |
|---|---:|
| Java | 9 (OOP, inheritance, polymorphism, encapsulation, abstraction, collections, exceptions, multithreading, Java 8+) |
| DSA | 7 (arrays, strings, linked lists, stacks/queues, trees, sorting/searching, complexity) |
| SQL | 6 (joins, subqueries, GROUP BY/HAVING, indexes, normalization, PK/FK) |
| Spring Boot | 6 (architecture, DI, REST, Data JPA/Hibernate, Security, microservices) |
| React | 5 (components/props/state, hooks, useEffect, Context, routing) |
| Interview | 6 (Java, SQL, Spring Boot, React questions, HR/STAR, coding exercises) |
| Career | 4 (resume, project explanation, DSA/Java roadmaps) |
| Placement | 1 (preparation schedule) |

Matching normalizes case/punctuation and scores question keywords; a low-confidence match returns **no invented answer** — instead it offers suggested questions. Every answer is labelled `Built-in answer` and never attributed to a live provider.

### 2. Provider abstraction (free tier only)
- `GroqApiClient.java` — HTTPS-only `https://api.groq.com/openai/v1/chat/completions`, bearer header auth, system prompt, model from config, bounded history (last 8 turns), 700 max tokens, connect/read timeouts, sanitized 400/401/403/404/429/5xx and network error mapping.
- `GeminiApiClient.java` (existing) — retained and selectable via `AI_PROVIDER=gemini`.
- `HybridMentorService.java` — consent-gated routing, fail-closed defaults, per-user and global rate limits, input validation (blank/length), history/context bounds, and FAQ fallback with an explicit `notice` when a live provider fails.
- `MentorAnswer.java` — unified DTO exposing `source`, `label`, `category`, `model`, `suggestions`, `notice`; frontend cannot mistake a built-in answer for AI output.
- `MentorController.java` — `POST /api/ai/mentor/ask` and `GET /api/ai/mentor/topics`, both authenticated (`STUDENT`/`TRAINER`); existing `/chat` and `/status` endpoints untouched.
- `GeminiMentorStatus` extended with non-secret `provider`, `groqConfigured`, `geminiConfigured`, `fallbackMode` — **no key value ever returned**.
- Placeholder keys (`REPLACE_WITH…`, `YOUR_…`) count as missing; invalid model IDs are rejected; startup log reports flags only.

### 3. Unified response behaviour
| Condition | Result |
|---|---|
| No provider configured | Built-in FAQ answer or suggested questions, labelled `Built-in answer` |
| Provider configured **and** consent accepted | Live response labelled `Groq · live AI` / `Gemini · live AI`, model shown |
| Provider configured but 429 / invalid key / timeout / offline | Built-in answer + notice `Live AI is unavailable: …` when `AI_FALLBACK_MODE=faq` |
| `AI_FALLBACK_MODE=none` | Fail closed with sanitized error |
| Context sharing | Only when consent **and** explicit context checkbox are enabled |

### 4. Interface redesign
`AIMentorDrawer.jsx` rebuilt with: welcome message, category chips loaded from `/topics`, clickable suggested questions, chat history, textarea with Enter-to-send / Shift+Enter newline, send button, loading indicator, copy answer, clear conversation, inline quota/config errors with retry, and a consent panel with free-tier disclosure. Status chip shows **Built-in FAQ** or **Live AI**. Mobile layout uses existing responsive drawer styles; all text ≥13px.

### 5. Render environment-variable guide (owner-only; names only)
FAQ works with **none** of these set. To enable a free-tier live provider in the Render backend service:

```
GROQ_ENABLED=true
GROQ_API_KEY=<free-tier Groq API key>
GROQ_MODEL=openai/gpt-oss-20b
AI_PROVIDER=groq
AI_FALLBACK_MODE=faq
AI_CONNECT_TIMEOUT_MS=3000
AI_RESPONSE_TIMEOUT_MS=20000
```

Alternative Gemini provider (never enable billing):

```
GEMINI_ENABLED=true
GEMINI_API_KEY=<free-tier Google AI Studio key>
GEMINI_MODEL=gemini-3.1-flash-lite
AI_PROVIDER=gemini
GEMINI_FREE_TIER_ONLY=true
```

`GROQ_ENABLED` / `GEMINI_ENABLED` default to `false`; no real key exists in the repository. Never paste keys into GitHub, frontend env, chat, screenshots or logs. Confirm `GET /api/ai/mentor/status` (authenticated) reports the expected flags before any live smoke test. **Neither provider was configured or contacted in this phase.**

---

## Tests executed (actual)

### Backend — 137 tests, 0 failures (BUILD SUCCESS)
- New: `MentorFaqServiceTest` (category coverage, normalized keyword matching, concrete answers, no invention).
- New: `GroqApiClientTest` (payload contract, bounded history, response parsing, placeholder/disabled key handling).
- New: `HybridMentorServiceTest` (FAQ-first routing, provider switching, consent gating, quota fallback, fail-closed mode, validation, rate limiting, bounded history).
- New: `MentorControllerIntegrationTest` (401 unauthorized, authenticated built-in answer, unknown-question suggestions, safe status, topics).
- All 113 pre-existing tests remain green (auth, payments, execution, Gemini status/consent).

### Frontend — 97 tests, 0 failures (16 files)
- Rewritten `aiMentor.test.jsx` and `aiMentorGemini.test.jsx` for the hybrid contract: one response per send, in-flight duplicate prevention, suggested questions, copy/clear, history persistence, Escape/focus, built-in labelling, consent and context payload rules, 429/503 messages, status states, no secret rendering.
- New `navbarPhase43.test.jsx`: 4 primary links, 6 More routes, navigation to every route, active highlighting, Escape, preserved search/theme/notifications/profile, grouped mobile menu.
- `phase33-ui-repair.test.jsx` updated to the new built-in-answer contract; no assertion weakened.

### Quality gates
`npm run lint`: **0 errors** / 16 warnings (baseline pattern). Production build **PASS** (3.20s). `git diff --check` exit 0 after EOL normalization. Encoding audit: 0 findings. Secret scan: no real secrets — only `.env.example` placeholders, env-property placeholders and regex literals inside tests.

---

## API verification
**Local, mocked only.** A local mock server served `/status` (unconfigured), `/topics` and `/ask` (built-in answers). Browser flow confirmed: welcome → category chips → suggested question → built-in answer labelled `Built-in answer`, status chip `Built-in FAQ`, 3 bubbles, min font 13px, no overflow at all six viewports. **No live Groq or Gemini request was made; no real provider answer was produced or claimed.** Production endpoints were not probed in this phase.

---

## Remaining blockers
1. Owner must configure Render variables and redeploy before live AI works; FAQ works without them.
2. No authorized API key → live Groq/Gemini smoke test, quota and error verification remain pending.
3. Deployment/commit/push not authorized for this phase; HEAD remains `722de85`, nothing staged or committed.
4. Provider rate limits are per-instance (in-memory); a shared limiter would need Redis for multi-instance deployments.

## Files changed
**Backend:** `MentorFaqService`, `GroqApiClient`, `HybridMentorService`, `MentorAnswer`, `MentorController` (new); `GeminiMentorConfig`, `GeminiMentorController`, `GeminiMentorStatus`, `application.properties`, `.env.example` (modified); four new test classes.
**Frontend:** `Navbar.jsx`, `AIMentorDrawer.jsx`, `mentorApi.js`, `phase32.css`, three test files (modified); `navbarPhase43.test.jsx` (new).
**Evidence:** `PHASE-43-NAV-DESKTOP.png`, `PHASE-43-NAV-MOBILE.png`, `PHASE-43-MENTOR-DESKTOP.png`, `PHASE-43-MENTOR-MOBILE.png`, this report.

All eight protected untracked files and all earlier phase artifacts remain untouched.
