# Production Preflight Checklist â€” Automated Job Ingestion (Milestone 7A)

**Status:** Read-only preparation. No production access/changes performed.
**Source of truth:** `job-ingestion-final-readiness-report.md`, `job-ingestion-production-migration-plan.md`, `V1__job_ingestion_schema.sql`, and inspected code/config.
**Verdict for this milestone:** READY WITH EXTERNAL PREREQUISITES (documentation/preflight package prepared; production inspection/migration/credentials remain external).

## 0) Repository safety (completed locally)
- [x] Branch recorded: `feature/automated-job-discovery`
- [x] HEAD recorded: `033416f3b37797ed87fa5464eb98b809ab2eade2`
- [x] Git status recorded before/after doc creation (pre-existing modified/untracked files preserved)
- [x] No reset/clean/stash/overwrite/commit/push/merge/deploy
- [x] No Aiven/Render/Vercel access, no production SQL/Flyway execution, no env changes, no bootstrap, no ingestion/expiry enablement

## 1) Read-only database preflight (authorized operator only)
Use `production-read-only-sql-checks.sql`. Record outputs.

### A. Identity / engine
- [ ] Confirm intended Aiven MySQL database/host (`SELECT DATABASE()`, version).
- [ ] Confirm MySQL 8.4 and InnoDB support.
- [ ] Export table list for the target schema.

### B. Ingestion tables
- [ ] `job_ingestion_locks` exists (or adoption plan chosen for fresh DB).
- [ ] `job_ingestion_runs` exists.
- [ ] Columns/types/nullability/PK match V1/entity (`DATETIME(6)` for lock/run timestamps).
- [ ] Indexes exist: `PRIMARY(lock_name)`, `uk_ingestion_run_id`, `idx_ingestion_run_started`, `idx_ingestion_run_status`.

### C. job_postings dedupe guard (critical)
- [ ] `job_postings.dedupe_key` column exists.
- [ ] At least one UNIQUE index on `dedupe_key` exists (name may be `uk_job_dedupe` or Hibernate-generated).
- [ ] No duplicate non-NULL `dedupe_key` groups.
- [ ] If duplicates exist: STOP. Manual reconciliation + approval required. No automatic delete/merge.

### D. Flyway readiness
- [ ] Check whether `flyway_schema_history` exists.
- [ ] If exists: no failed rows; review applied versions/checksums; confirm whether V1 already applied.
- [ ] Classify DB state: fresh empty / existing pre-Flyway tables / existing Flyway history.
- [ ] Do not run baseline/migrate until classification + duplicate check + backup are complete.

## 2) Environment-variable readiness (Render, no changes now)
Use `production-environment-variable-matrix.md`.
- [ ] Confirm DB/JWT/OAuth/mail/payment vars already correct (no secret values in tickets).
- [ ] Set/review `FLYWAY_ENABLED=false` (default) until approved migration window.
- [ ] Set/review `JPA_DDL_AUTO=update` (do not global-validate until full schema migrated).
- [ ] Set `JOB_INGESTION_ENABLED=false`.
- [ ] Set `JOB_EXPIRY_ENABLED=false`.
- [ ] Confirm provider board vars empty or intentionally unset until provider verification.
- [ ] Confirm `BOOTSTRAP_SUPER_ADMIN_ENABLED=false`.
- [ ] Confirm lock settings acceptable (`PT15M` lease / `PT5M` heartbeat / `PT10S` retry) or approved override.

## 3) Administrator readiness (no account changes)
- [ ] Confirm authorized admin account exists and is verified (read-only SQL by actual mapping).
- [ ] Confirm required role (`ADMIN`/`SUPER_ADMIN`/`ORG_ADMIN` as intended) exists on that account.
- [ ] Confirm bootstrap target email is correct only if bootstrap is ever approved (normally disabled).
- [ ] Confirm bootstrap remains disabled in Render.
- [ ] Confirm no startup path can modify existing accounts when disabled.
- [ ] Safe auth check plan: after deploy, call admin ingestion status with authorized admin token; expect 200; anonymous/student/trainer expect 401/403.

## 4) Provider readiness (no external calls now)
- [ ] Ashby board identifiers confirmed by owner.
- [ ] Lever board identifiers confirmed by owner.
- [ ] Lever API base confirmed (`api.lever.co` vs EU).
- [ ] Feed URLs/tokens/allowlist confirmed if used.
- [ ] Rate limit/timeout/error-handling expectations reviewed.
- [ ] Monitoring owner assigned for provider 429/5xx/failures.

## 5) Deployment/migration sequence (approved window only)
- [ ] Backup owner/restore procedure confirmed.
- [ ] Read-only checks completed and archived.
- [ ] Duplicate dedupe keys resolved (manual) or confirmed none.
- [ ] Migration/adoption command approved (no execution in preflight).
- [ ] Post-migration verification queries prepared.
- [ ] Rollback/restore-forward owner assigned.

## 6) Post-deploy smoke plan (ingestion/expiry still disabled)
- [ ] `/api/health/live` and `/api/health/ready` OK.
- [ ] Flyway history shows expected V1 state (if migration performed).
- [ ] Dedupe unique index present.
- [ ] Admin ingestion status endpoint returns disabled-safe status for authorized admin.
- [ ] Anonymous/student/trainer cannot access admin ingestion endpoints.
- [ ] `JOB_INGESTION_ENABLED=false`, `JOB_EXPIRY_ENABLED=false` confirmed.
- [ ] No unexpected scheduled ingestion/expiry activity in logs.
- [ ] No stale RUNNING ingestion rows created by startup.

## 7) Explicit blockers (must be closed before enablement)
- [ ] Production DB inspected read-only.
- [ ] Duplicate dedupe keys = 0 or manually reconciled with approval.
- [ ] Unique dedupe index present/verified.
- [ ] Flyway adoption/migration applied or baselined as approved.
- [ ] Admin role/account verified.
- [ ] Provider config/credentials verified.
- [ ] Monitoring/alerts/recovery owner assigned.
- [ ] Explicit approval to enable ingestion/expiry.
