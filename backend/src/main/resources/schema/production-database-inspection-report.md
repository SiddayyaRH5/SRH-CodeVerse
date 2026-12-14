# Production Database Inspection Report (Milestone 7B â€” READ-ONLY)

## 1. Inspection date and database identity (no secrets)
- **Inspection date:** 2026-12-15 (local session)
- **Inspector mode:** Read-only preparation only; **no production database connection was made**.
- **Repository / branch / HEAD:** `SiddayyaRH5/SRH-CodeVerse` / `feature/automated-job-discovery` / `033416f3b37797ed87fa5464eb98b809ab2eade2` (unchanged)
- **Target (intended):** SRH CodeVerse production MySQL on Aiven (identity not confirmed by live connection)
- **Database identity (host/db/user/version):** **NOT VERIFIED / BLOCKED** â€” no authorized read-only production credentials or secure connection channel were available in this environment. No connection string/password/token/secret was requested or exposed.

| Check | Status | Evidence / note |
|---|---|---|
| Authorized read-only DB credentials available | BLOCKED | Not provided in environment; cannot be requested in chat. |
| Connection points to intended production DB | NOT VERIFIED | No connection performed. |
| Current database name | NOT VERIFIED | No connection performed. |
| Connection identity | NOT VERIFIED | No connection performed. |
| DB timezone / session timezone | NOT VERIFIED | No connection performed. |

## 2. MySQL version and storage engines
| Check | Status | Evidence / note |
|---|---|---|
| MySQL version | NOT VERIFIED | Requires live read-only query (`SELECT @@version`). |
| InnoDB engine availability/default | NOT VERIFIED | Requires live read-only query (`information_schema.ENGINES`). |
| Available tables | NOT VERIFIED | Requires live read-only query (`information_schema.TABLES`). |

## 3. Ingestion table structure
Expected reference: `backend/src/main/resources/db/migration/mysql/V1__job_ingestion_schema.sql` and entities `JobIngestionLock`, `JobIngestionRun`, `JobPosting`.

| Table / check | Status | Evidence / note |
|---|---|---|
| `job_ingestion_locks` exists | NOT VERIFIED | No production DB access. |
| `job_ingestion_locks` columns/types/nullability/PK/defaults/engine | NOT VERIFIED | Expected by V1: `lock_name` VARCHAR(64) PK NOT NULL, `owner_id` VARCHAR(64) NOT NULL, `acquired_at` DATETIME(6) NOT NULL, `expires_at` DATETIME(6) NOT NULL, InnoDB. |
| `job_ingestion_runs` exists | NOT VERIFIED | No production DB access. |
| `job_ingestion_runs` columns/types/nullability/PK/indexes/defaults/engine | NOT VERIFIED | Expected by V1: `id` BIGINT PK AI, `run_id` VARCHAR(64) UNIQUE NOT NULL, `trigger_type`/`status` VARCHAR(20) NOT NULL (`status` default `RUNNING`), `started_at` DATETIME(6) NOT NULL, `finished_at` DATETIME(6) NULL, counters INT NOT NULL default 0, `error_message`/`source_stats_json` TEXT NULL, indexes `idx_ingestion_run_started`, `idx_ingestion_run_status`, InnoDB. |
| `job_postings` exists | NOT VERIFIED | No production DB access. |
| `job_postings` ingestion-relevant columns (`dedupe_key`, status/source/expiry/verification fields) | NOT VERIFIED | Requires live schema inspection. |
| `DATETIME(6)` precision verified where required | NOT VERIFIED | Critical for lease clock comparisons; requires live schema inspection. |

## 4. Flyway history status
| Check | Status | Evidence / note |
|---|---|---|
| `flyway_schema_history` exists | NOT VERIFIED | No production DB access. |
| Applied versions/descriptions/checksums | NOT VERIFIED | No production DB access. |
| Failed migration rows | NOT VERIFIED | No production DB access. |
| V1 recorded | NOT VERIFIED | No production DB access. |
| Baseline/migration/repair executed | NOT APPLICABLE | Explicitly not performed. |

## 5. Dedupe unique-index verification
| Check | Status | Evidence / note |
|---|---|---|
| `job_postings.dedupe_key` column exists | NOT VERIFIED | No production DB access. |
| Unique index exists on `dedupe_key` | NOT VERIFIED | Expected: at least one unique index covering `dedupe_key` (name may be `uk_job_dedupe` or Hibernate-generated). |
| Unique index covers exactly intended column | NOT VERIFIED | No production DB access. |
| Multiple unnecessary unique indexes | NOT VERIFIED | No production DB access. |
| Index definitions match expected application behavior | NOT VERIFIED | Application requires unique dedupe protection for ingestion upsert/duplicate prevention; runtime schema guard blocks ingestion when missing. |

## 6. Duplicate-key findings
| Check | Status | Evidence / note |
|---|---|---|
| Duplicate non-null `dedupe_key` groups | NOT VERIFIED | No production DB access. Read-only detection SQL prepared in `production-read-only-sql-checks.sql` (not executed). |
| Null `dedupe_key` rows | NOT VERIFIED | No production DB access. |
| Data reconciliation/deletion | NOT APPLICABLE | Explicitly not performed; must be manual/approved if duplicates exist. |

## 7. Entity/schema compatibility
| Check | Status | Evidence / note |
|---|---|---|
| `JobIngestionLock` entity vs production schema | NOT VERIFIED | Local code expects lock_name PK + owner_id/acquired_at/expires_at DATETIME(6). Production schema not inspected. |
| `JobIngestionRun` entity vs production schema | NOT VERIFIED | Local code expects run_id unique, status/trigger_type, DATETIME(6), counters, indexes. Production schema not inspected. |
| `JobPosting` entity/repo native SQL vs production schema | NOT VERIFIED | Requires confirmation of dedupe_key unique index and ingestion columns. Production schema not inspected. |
| Runtime ingestion schema guard compatibility | VERIFIED (local code) | `JobIngestionSchemaGuard` fails closed when unique `dedupe_key` index is missing; does not mutate DB. Production presence of index remains unverified. |

## 8. Differences from V1
| Check | Status | Evidence / note |
|---|---|---|
| Actual production schema compared to V1 | NOT VERIFIED | No production DB access. |
| Exact differences | NOT VERIFIED | Cannot be determined without live inspection. |
| Local V1 reference reviewed | VERIFIED | `V1__job_ingestion_schema.sql` creates ingestion lock/run tables idempotently, adds run indexes conditionally, and adds unique `job_postings.dedupe_key` index only when table exists and no unique dedupe index exists. |

## 9. Migration adoption recommendation
- **Recommendation:** **Do not execute migration/baseline now.** Inspection is blocked.
- Required before migration planning approval:
  1. Provide/authorize read-only production DB access via secure channel (not chat secrets).
  2. Confirm database identity (host/db/version) is the intended Aiven production DB.
  3. Run `production-read-only-sql-checks.sql` (read-only) and archive outputs.
  4. Confirm no duplicate non-null `dedupe_key` values.
  5. Confirm `job_postings.dedupe_key` unique index state and ingestion table structure.
  6. Confirm Flyway history state and choose adoption path (fresh / existing-no-history / existing-with-history) per `production-deployment-runbook.md`.

## 10. Blockers and required approvals
| Blocker | Status | Required action / approval |
|---|---|---|
| No authorized read-only production DB connection | BLOCKED | Provide secure, read-only Aiven MySQL access to an authorized operator/session (no secrets in chat). |
| Database identity unconfirmed | BLOCKED | Confirm intended production DB before any further checks. |
| Schema/table/index/duplicate/Flyway inspection not executed | BLOCKED | Run read-only checks after access is authorized. |
| Migration/baseline/deploy/enablement | NOT APPLICABLE | Not authorized; remains prohibited. |

## 11. Final verdict
**INSPECTION BLOCKED**

No production writes, no migration, no baseline, no repair, no deployment, no configuration changes, and no ingestion/expiry activation were performed.

**Prepared local artifact for authorized read-only inspection:** `backend/src/main/resources/schema/production-read-only-sql-checks.sql` (non-mutating; verified no mutating SQL statements).
