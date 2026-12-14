# Production Environment-Variable Matrix (Render) â€” Job Ingestion Preflight

**Scope:** SRH CodeVerse backend (Spring Boot). Source of truth: `backend/src/main/resources/application.properties` and code inspected 2026-12-14.
**No secret values. No Render changes. No ingestion/expiry/bootstrap enablement.**

## Global rules
- Set secrets only in Render secret/environment settings (never in git).
- Keep `JOB_INGESTION_ENABLED=false` and `JOB_EXPIRY_ENABLED=false` for first production deployment.
- Keep `BOOTSTRAP_SUPER_ADMIN_ENABLED=false` unless an explicitly approved one-time bootstrap window is active; remove/disable after use.
- Prefer explicit values over defaults for production-critical settings.
- After env changes, redeploy/restart backend (Spring properties are read at startup).

## Matrix

| Variable | Purpose | Required/Optional | Safe default (code) | Production value source | Validation rule | Restart required |
|---|---|---|---|---|---|---|
| `DB_URL` | MySQL JDBC URL | Required | local dev JDBC URL | Render/Aiven secret env | Must point to intended Aiven MySQL 8.4 DB; include required JDBC params; never local/dev DB | Yes |
| `DB_USERNAME` | DB user | Required | `root` (dev) | Render secret | Least-privilege app user; not admin/root in prod | Yes |
| `DB_PASSWORD` | DB password | Required | empty (dev) | Render secret | Non-empty secret; never logged | Yes |
| `DB_POOL_MAX_SIZE` | Hikari max pool | Optional (set explicitly) | `3` | Render env | Integer >=1; keep small for Aiven free tier and instance count | Yes |
| `DB_POOL_MIN_IDLE` | Hikari min idle | Optional | `1` | Render env | 0 <= minIdle <= max | Yes |
| `JPA_DDL_AUTO` | Hibernate schema mode | Required to decide explicitly | `update` | Render env | **Keep `update` until full schema is Flyway-covered**. Do NOT set global `validate` before full migration coverage. For ingestion-only migration path only after verification. | Yes |
| `FLYWAY_ENABLED` | Enable Flyway migrations | Required to decide explicitly | `false` | Render env | `false` until approved migration window; `true` only with reviewed Flyway/adoption plan | Yes |
| `JOB_INGESTION_ENABLED` | Master gate for manual/scheduled ingestion | Required | `false` | Render env | Must remain `false` until all preflight blockers closed and explicit approval given | Yes |
| `JOB_EXPIRY_ENABLED` | Master gate for scheduled expiry | Required | `false` | Render env | Must remain `false` until approved; manual/service expiry behavior should be reviewed before enablement | Yes |
| `JOB_INGESTION_CRON` | Ingestion schedule | Optional when disabled | `0 0 6 * * *` | Render env | Valid Spring cron (6 fields); reviewed with ops | Yes |
| `JOB_EXPIRY_CRON` | Expiry schedule | Optional when disabled | `0 30 6 * * *` | Render env | Valid Spring cron | Yes |
| `JOB_INGESTION_ASHBY_BOARDS` | Ashby board sources (`slug:Company,...`) | Required before Ashby ingestion enablement | empty | Render env | Comma-separated `slug:Company`; slug `[a-z0-9_-]+`; empty means no Ashby source | Yes |
| `JOB_INGESTION_LEVER_BOARDS` | Lever board sources (`slug:Company,...`) | Required before Lever ingestion enablement | empty | Render env | Same format as Ashby | Yes |
| `JOB_INGESTION_LEVER_API_BASE` | Lever API base | Optional | `https://api.lever.co` | Render env | Must be allowlisted host (`api.lever.co` or `api.eu.lever.co`) | Yes |
| `JOB_INGESTION_GREENHOUSE_BOARDS` | Greenhouse boards | Optional | empty | Render env | Only approved board identifiers; verify source before enablement | Yes |
| `JOB_INGESTION_FEED_URLS` | JSON feed URLs | Optional | empty | Render env | Only trusted HTTPS feeds; host allowlist configured | Yes |
| `JOB_INGESTION_FEED_TOKEN` | Feed bearer token | Optional secret | empty | Render secret | Set only if feed requires it; never log | Yes |
| `JOB_INGESTION_ALLOWED_FEED_HOSTS` | Allowed feed hosts | Required when feeds used | empty | Render env | Explicit host allowlist; no wildcard | Yes |
| `JOB_INGESTION_LOCK_LEASE` | DB lease duration | Optional (review) | `PT15M` | Render env | ISO-8601 duration; must be > heartbeat interval and cover realistic run time with margin | Yes |
| `JOB_INGESTION_LOCK_HEARTBEAT` | Heartbeat interval | Optional (review) | `PT5M` | Render env | ISO-8601 duration; < lease; frequent enough to prevent expiry during healthy run | Yes |
| `JOB_INGESTION_LOCK_HEARTBEAT_RETRY_DELAY` | Heartbeat retry delay | Optional (review) | `PT10S` | Render env | ISO-8601 duration; small but non-zero | Yes |
| `BOOTSTRAP_SUPER_ADMIN_ENABLED` | One-time super-admin bootstrap | Optional; keep disabled | `false` | Render env (temporary only) | `false` normally. If ever used: controlled window only, then remove/disable | Yes |
| `BOOTSTRAP_SUPER_ADMIN_TARGET_EMAIL` | Bootstrap target account email | Required only if bootstrap enabled | empty | Render env/secret as policy | Exact verified existing account email; valid email format | Yes |
| `BOOTSTRAP_SUPER_ADMIN_SECRET` | Bootstrap secret | Required only if bootstrap enabled | empty | Render secret | >=16 chars, strong random; never logged; remove after use | Yes |
| `JWT_SECRET` | JWT signing secret | Required | none (must be set) | Render secret | Strong random secret; unchanged rollout plan | Yes |
| `FRONTEND_BASE_URL` | OAuth/frontend redirects | Required | `https://srh-codeverse.vercel.app` | Render env | Correct production frontend URL | Yes |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | Google OAuth | Optional | empty | Render secrets | Both set or both empty; if empty provider disabled | Yes |
| `GITHUB_CLIENT_ID` / `GITHUB_CLIENT_SECRET` | GitHub OAuth | Optional | empty | Render secrets | Both set or both empty | Yes |
| `OTP_*`, `BREVO_API_KEY`, `MAIL_*` | OTP/email | As currently used | see properties | Render secrets | Existing production policy; not ingestion-specific | Yes |
| `CODEVERSE_ANALYTICS_TIMEZONE` | Analytics timezone | Optional | empty (JVM default) | Render env | IANA timezone if set; scheduler uses code-level `Asia/Kolkata` separately | Yes |
| Logging levels (`logging.level.*`) | Operational noise control | Optional | WARN for security/hibernate | Render env/properties | Do not enable DEBUG for secrets/auth in prod | Yes |

## Intended disabled-state (first deployment)
- `JOB_INGESTION_ENABLED=false`
- `JOB_EXPIRY_ENABLED=false`
- `BOOTSTRAP_SUPER_ADMIN_ENABLED=false`
- Ashby/Lever/feed board vars may remain empty until provider verification is approved.
- `FLYWAY_ENABLED=false` unless/ until the approved migration window runs with the agreed adoption command.

## Not verified (external)
- Actual Render values/secrets.
- Actual Aiven JDBC/user/password.
- Actual Ashby/Lever board identifiers/credentials.
- Whether production has the intended admin account/email.
