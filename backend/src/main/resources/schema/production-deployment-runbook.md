# Production Deployment Runbook â€” Automated Job Ingestion (Controlled)

**Status:** Documentation only. No commands below were executed. No production access performed.
**Applies to:** `feature/automated-job-discovery` code state at `033416f3b37797ed87fa5464eb98b809ab2eade2` (local) plus reviewed preflight docs.

## Preconditions (all required before any production action)
- Authorized operator with Aiven/Render access approved.
- Backup/restore owner identified.
- `production-read-only-sql-checks.sql` executed read-only and outputs archived.
- `production-environment-variable-matrix.md` reviewed.
- `JOB_INGESTION_ENABLED=false`, `JOB_EXPIRY_ENABLED=false`, `BOOTSTRAP_SUPER_ADMIN_ENABLED=false`.
- No duplicate non-NULL `job_postings.dedupe_key` values (or manual reconciliation completed and approved).
- Decision recorded: fresh DB / existing pre-Flyway DB / existing Flyway history.

## Stage 1 â€” Backup and read-only inspection
1. Confirm backup/snapshot exists and restore procedure is known (owner, ETA, last restore test).
2. Confirm target DB identity (host/db/version) matches intended Aiven production.
3. Run read-only SQL checks (Sections A-E). Save output.
4. **Stop** if any of these are true:
   - wrong database,
   - duplicate dedupe keys found,
   - Flyway history has failed rows not understood,
   - schema does not match expected migration/entity contract.

## Stage 2 â€” Schema adoption (approved maintenance window only)
Do not execute during preflight. Choose exactly one path.

### Path A: Existing DB, no Flyway history, ingestion tables/schema already present (expected current shape)
1. Backup confirmed.
2. Verify schema matches V1 + entities (columns/types/indexes/PK/unique dedupe index).
3. Run Flyway with baseline at version 0 so V1 executes conditionally (safe/idempotent for guarded objects):
   - set `FLYWAY_ENABLED=true`
   - set `spring.flyway.baseline-on-migrate=true` (temporary, controlled)
   - set `spring.flyway.baseline-version=0`
   - set `spring.flyway.baseline-description=existing-schema-before-ingestion-migration`
   - keep `JPA_DDL_AUTO=update`
4. Start app/migration job and confirm V1 success in `flyway_schema_history`.
5. Remove temporary baseline-on-migrate setting after successful adoption (return to default false).

### Path B: Existing DB already exactly matches V1 and no history (only with proof)
- Baseline at version 1 instead of 0, only after explicit schema proof. Otherwise use Path A.

### Path C: Fresh DB
1. `FLYWAY_ENABLED=true` for migration.
2. Run migrations; confirm V1 applied.
3. Confirm `job_postings` ends with a UNIQUE index on `dedupe_key` before enabling ingestion. (If `job_postings` was absent when V1 ran, V1 may skip dedupe index; Hibernate may create later â€” verify end state; do not enable ingestion until unique index exists.)

### Migration verification (all paths)
- `flyway_schema_history` has V1 success (or approved baseline record).
- `job_ingestion_locks`/`job_ingestion_runs` exist, InnoDB, expected columns/indexes.
- UNIQUE index on `job_postings.dedupe_key` exists.
- No duplicate dedupe keys.
- App startup succeeds.

### Migration failure response
- Do not run destructive cleanup.
- If Flyway fails due to duplicate dedupe keys: keep ingestion disabled, reconcile manually, restore/retry only with approval.
- If Flyway records failed migration: investigate cause; fix-forward with new migration only; do not edit applied migration files.
- If app fails after migration: rollback app version; DB restore only per backup owner decision.

## Stage 3 â€” Backend deployment (ingestion still disabled)
1. Deploy code revision containing 6C-19/20/21 fixes.
2. Confirm env vars present (see matrix). No secrets in logs/tickets.
3. Keep `JOB_INGESTION_ENABLED=false`, `JOB_EXPIRY_ENABLED=false`.
4. Keep `JPA_DDL_AUTO=update` (global validate unsafe until full schema covered).
5. Restart/redeploy.
6. Verify health endpoints.

## Stage 4 â€” Administrative verification
1. Confirm authorized admin account exists and has required role (read-only DB check).
2. Do not create/modify accounts in production during preflight.
3. If one-time bootstrap is ever approved: separate controlled window, strong secret, verified target email, enable only temporarily, confirm role grant, then remove bootstrap env vars.
4. Verify admin endpoint auth: authorized admin gets 200 from ingestion status; anonymous 401; STUDENT/TRAINER 403.

## Stage 5 â€” Provider/scheduler verification (still disabled)
1. Confirm Ashby/Lever board IDs, API base, feed allowlists/tokens.
2. Confirm timezone `Asia/Kolkata` is acceptable.
3. Confirm lease/heartbeat values (`PT15M`/`PT5M`/`PT10S` or approved).
4. Confirm logs/alerts for run failure, lock ownership loss, heartbeat failure, stale RUNNING rows.
5. Do not enable scheduler-driven ingestion/expiry.

## Stage 6 â€” Post-deploy read-only smoke tests
- Health: `/api/health/live`, `/api/health/ready`.
- DB: V1 history, lock/runs tables, unique dedupe index, no duplicates.
- Admin API: status/runs readable by authorized admin; writes still blocked by disabled flag until approval.
- Confirm no scheduled ingestion/expiry executed (logs + runs table).
- Confirm no lock row stuck owned after startup smoke.

## Stage 7 â€” Enablement gate (separate approval, later)
Only after all blockers closed:
1. Enable `JOB_EXPIRY_ENABLED=true` first or ingestion first? choose by ops approval (default keep both false). Prefer controlled manual run before schedule.
2. Enable `JOB_INGESTION_ENABLED=true` only after dedupe index verified, providers verified, monitoring active.
3. Trigger one manual admin run, observe lock/run rows/logs/provider counts.
4. Monitor for duplicates, ownership loss, stuck RUNNING, provider 429/5xx.

## Rollback / incident procedure
- **App rollback:** redeploy previous known-good image; keep ingestion/expiry disabled.
- **Bad config:** revert env vars; restart.
- **Failed migration:** do not edit applied migration; fix-forward with new version after root cause. Restore DB only with backup-owner approval.
- **Stale lock:** do not manually delete rows blindly. Use read-only inspection (`job_ingestion_locks` owner/expires_at), confirm no active owner process, follow verified recovery SQL/procedure approved by engineering.
- **Stale RUNNING run:** inspect `job_ingestion_runs` and lock row; determine if owner alive; recover with audited manual procedure only.
- **Provider incident:** disable ingestion flag, investigate logs, no data deletion.
- **Duplicate publication risk:** keep ingestion disabled; inspect dedupe key/index/duplicates; reconcile manually.

## Observability checklist
- Run start/finish/failure logs.
- Lock acquire/release/ownership-lost logs.
- Heartbeat failure logs.
- Provider per-source error counts in run stats.
- DB checks: latest run status, stale RUNNING, lock expiry, duplicate dedupe keys.
