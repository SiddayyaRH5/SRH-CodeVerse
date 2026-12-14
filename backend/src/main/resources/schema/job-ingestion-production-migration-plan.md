# Job Ingestion Production Migration Plan (Phase 6C-19)

**Status:** documented only. Do NOT execute against production (Aiven/Render/Vercel) as part of this phase. Ingestion remains disabled until all prerequisites pass.

## Scope
Versioned Flyway migration `V1__job_ingestion_schema.sql` manages:
- `job_ingestion_locks` (distributed lease row; PK `lock_name`; `DATETIME(6)` timestamps)
- `job_ingestion_runs` (run history; unique `run_id`; indexes on `started_at`, `status`)
- Unique `dedupe_key` guard on `job_postings(dedupe_key)` **when `job_postings` exists and no unique index on `dedupe_key` is already present** (name may differ if created by Hibernate).

Out of scope / not migrated: the rest of the application schema (users/courses/etc.) is still managed by Hibernate `ddl-auto` today. Do not switch global `ddl-auto` to `validate` until every required table/column is covered by migrations.

## Pre-migration (required)
1. **Backup** the production MySQL database (Aiven snapshot/backup) and confirm restore point.
2. **Schema inspection** (read-only): confirm tables/columns/indexes/engines for `job_ingestion_locks`, `job_ingestion_runs`, `job_postings` (especially `dedupe_key` column type/nullability and any existing unique index on `dedupe_key`).
3. **Duplicate detection (must be clean before unique index):**
   ```sql
   SELECT dedupe_key, COUNT(*) c
   FROM job_postings
   WHERE dedupe_key IS NOT NULL
   GROUP BY dedupe_key
   HAVING c > 1;
   ```
   If any rows return: STOP. Do not auto-delete. Reconcile manually (review duplicate postings/applications, decide canonical row, preserve application/history references) then re-run detection until zero rows.
4. **Confirm ingestion is disabled** (no scheduler/worker active) during migration/adoption.
5. **Verify** MySQL 8.4 / InnoDB and that the application build includes `spring-boot-starter-flyway` + `flyway-mysql`.

## Existing-schema adoption (current production shape: tables created by `ddl-auto=update`)
`V1` is written to be conditional/idempotent for the owned objects, but **do not blindly run migrate on a non-empty DB without history** (Flyway will refuse; this was verified).

Recommended adoption procedure (staging first):
1. Take backup.
2. Run schema inspection + duplicate-dedupe-key check (above).
3. Compare actual schema to entity/migration (columns, types, nullability, PK/UK/index names, DATETIME(6)).
4. Initialize Flyway history with baseline at version `0` (so V1 executes) only after inspection passes:
   - `spring.flyway.enabled=true`
   - `spring.flyway.baseline-on-migrate=true`
   - `spring.flyway.baseline-version=0`
   - `spring.flyway.baseline-description=existing-schema-before-ingestion-migration`
   - keep `JPA_DDL_AUTO=update` (full schema not fully migrated yet)
5. Run migration. V1 will create missing ingestion tables/indexes conditionally; it will FAIL (loudly) if the `dedupe_key` unique index cannot be created (e.g., duplicates) — no silent data change.
6. Post-migration verification (read-only checks + app smoke): `flyway_schema_history` shows V1 success; lock/runs tables exist (InnoDB, DATETIME(6)); a unique index on `job_postings.dedupe_key` exists; lock acquire/renew/release and a protected write succeed on staging.

Alternative (only when inspection proves V1-equivalent schema already exists exactly): baseline at version `1` to record history without executing V1. Use only with explicit schema proof.

## Fresh database
- Enable Flyway and run migrations before/with app startup: `FLYWAY_ENABLED=true`.
- V1 creates `job_ingestion_locks` and `job_ingestion_runs`. It creates the `job_postings.dedupe_key` unique index only if `job_postings` already exists; on a fresh DB where Hibernate creates `job_postings` later, confirm the unique `dedupe_key` index exists before enabling ingestion (Hibernate entity declares it as unique, but provenance must be verified).

## Failure / rollback-forward
- Flyway records failed migrations; fix forward (do not edit applied migrations). For a failed V1 on a disposable/staging DB, repair only with understood cause.
- Do not drop tables or delete job rows as a rollback. Restore from backup for destructive recovery.
- If unique-index creation fails due to duplicates: keep ingestion disabled, reconcile duplicates, re-run.

## Configuration (defaults are safe)
- `spring.flyway.enabled` default `false` (`FLYWAY_ENABLED`).
- `spring.jpa.hibernate.ddl-auto` default `update` (`JPA_DDL_AUTO`).
- Target after full schema coverage: `FLYWAY_ENABLED=true` + `JPA_DDL_AUTO=validate`. Not safe until all entities are migrated.

## Prerequisites before enabling ingestion
- Migration applied/baselined successfully; schema verified.
- Dedupe unique index present and no duplicate `dedupe_key` values.
- L1–L5 verification suites green (incl. two-process MySQL harness / external MySQL).
- Production deployment/config plan approved separately. No activation performed here.