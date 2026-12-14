-- SRH CodeVerse Automated Job Ingestion - Production Preflight Read-Only SQL Checks
-- Target: MySQL 8.4 (Aiven). Run ONLY as read-only inspection. Do NOT run during peak traffic.
-- NO mutating statements are included. Do not execute Flyway/baseline/migration commands here.
--
-- How to use:
-- 1) Run Section A first and confirm you are on the intended database.
-- 2) Run Sections B-E and save outputs for review.
-- 3) If duplicate dedupe_key rows are found (Section D), STOP and require manual reconciliation.
-- 4) Do not run any schema/data change based on this file.

-- ============================================================
-- A. DATABASE IDENTITY / ENGINE
-- ============================================================

-- A1. Confirm current database and server identity.
SELECT DATABASE() AS current_database,
       @@hostname AS mysql_host,
       @@port AS mysql_port,
       @@version AS mysql_version,
       @@version_comment AS version_comment;

-- A2. Confirm InnoDB availability/default.
SELECT ENGINE, SUPPORT, COMMENT
FROM information_schema.ENGINES
WHERE ENGINE IN ('InnoDB')
ORDER BY ENGINE;

-- A3. List current tables (sanity check; confirms expected schema is present).
SELECT TABLE_NAME, ENGINE, TABLE_ROWS, CREATE_TIME, UPDATE_TIME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
ORDER BY TABLE_NAME;

-- A4. Flyway history table presence (read-only check).
SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'flyway_schema_history';

-- ============================================================
-- B. FLYWAY READINESS (run only if flyway_schema_history exists)
-- ============================================================

-- B1. Applied/recorded migrations (includes failed records if any).
SELECT installed_rank, version, description, type, script, checksum,
       installed_by, installed_on, execution_time, success
FROM flyway_schema_history
ORDER BY installed_rank;

-- B1 (portable form if your client requires schema-qualified access):
-- SELECT installed_rank, version, description, type, script, checksum,
--        installed_by, installed_on, execution_time, success
-- FROM flyway_schema_history
-- ORDER BY installed_rank;

-- B2. Failed Flyway records (must be zero before any adoption decision).
SELECT installed_rank, version, description, script, installed_on, success
FROM flyway_schema_history
WHERE success = 0
ORDER BY installed_rank;

-- B3. Whether V1 ingestion migration is recorded.
SELECT version, description, script, checksum, installed_on, success
FROM flyway_schema_history
WHERE version = '1'
ORDER BY installed_rank;

-- ============================================================
-- C. INGESTION TABLES - EXISTENCE / STRUCTURE
-- ============================================================

-- C1. Confirm ingestion tables exist.
SELECT TABLE_NAME, ENGINE, TABLE_COLLATION
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('job_ingestion_locks', 'job_ingestion_runs', 'job_postings')
ORDER BY TABLE_NAME;

-- C2. job_ingestion_locks columns (expected: lock_name PK VARCHAR(64) NOT NULL,
-- owner_id VARCHAR(64) NOT NULL, acquired_at DATETIME(6) NOT NULL, expires_at DATETIME(6) NOT NULL).
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_KEY, EXTRA, DATETIME_PRECISION
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'job_ingestion_locks'
ORDER BY ORDINAL_POSITION;

-- C3. job_ingestion_runs columns (expected: id PK AI BIGINT, run_id UNIQUE VARCHAR(64), trigger_type/status VARCHAR(20),
-- started_at DATETIME(6), finished_at DATETIME(6) NULL, counters INT default 0, error_message/source_stats_json TEXT NULL).
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_KEY, EXTRA, DATETIME_PRECISION
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'job_ingestion_runs'
ORDER BY ORDINAL_POSITION;

-- C4. Indexes/PK/unique keys for ingestion tables.
SELECT TABLE_NAME, INDEX_NAME, NON_UNIQUE, SEQ_IN_INDEX, COLUMN_NAME, INDEX_TYPE
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('job_ingestion_locks', 'job_ingestion_runs')
ORDER BY TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX;

-- C5. job_postings ingestion-relevant columns (dedupe/source/expiry/verification/status).
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_KEY, DATETIME_PRECISION
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'job_postings'
  AND COLUMN_NAME IN ('id', 'dedupe_key', 'status', 'source_name', 'source_url', 'external_id',
                      'canonical_url', 'discovered_at', 'last_verified_at', 'expires_at')
ORDER BY ORDINAL_POSITION;

-- ============================================================
-- D. DEDUPE KEY / UNIQUE INDEX VERIFICATION (CRITICAL)
-- ============================================================

-- D1. Does dedupe_key column exist?
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_KEY
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'job_postings'
  AND COLUMN_NAME = 'dedupe_key';

-- D2. All indexes that include dedupe_key (must show at least one UNIQUE/non_unique=0 index).
SELECT TABLE_NAME, INDEX_NAME, NON_UNIQUE, SEQ_IN_INDEX, COLUMN_NAME, COLLATION, INDEX_TYPE
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'job_postings'
  AND COLUMN_NAME = 'dedupe_key'
ORDER BY INDEX_NAME, SEQ_IN_INDEX;

-- D3. Unique-only view (pass condition: >=1 row with NON_UNIQUE=0 and SEQ_IN_INDEX=1).
SELECT INDEX_NAME, NON_UNIQUE, SEQ_IN_INDEX, COLUMN_NAME
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'job_postings'
  AND COLUMN_NAME = 'dedupe_key'
  AND NON_UNIQUE = 0
ORDER BY INDEX_NAME, SEQ_IN_INDEX;

-- D4. Duplicate non-NULL dedupe_key detection (MUST be zero rows before migration/index enforcement).
-- This query exposes only dedupe_key and count (no job content).
SELECT dedupe_key, COUNT(*) AS duplicate_count
FROM job_postings
WHERE dedupe_key IS NOT NULL
GROUP BY dedupe_key
HAVING COUNT(*) > 1
ORDER BY duplicate_count DESC, dedupe_key;

-- D5. Duplicate summary count (pass condition: duplicate_groups = 0).
SELECT COUNT(*) AS duplicate_groups
FROM (
    SELECT dedupe_key
    FROM job_postings
    WHERE dedupe_key IS NOT NULL
    GROUP BY dedupe_key
    HAVING COUNT(*) > 1
) d;

-- D6. NULL dedupe_key count (informational; NULLs do not conflict in MySQL unique indexes but
-- ingestion expects dedupe_key for managed jobs).
SELECT
    SUM(CASE WHEN dedupe_key IS NULL THEN 1 ELSE 0 END) AS null_dedupe_key_rows,
    SUM(CASE WHEN dedupe_key IS NOT NULL THEN 1 ELSE 0 END) AS non_null_dedupe_key_rows,
    COUNT(*) AS total_rows
FROM job_postings;

-- ============================================================
-- E. READINESS SUMMARY (interpretation aid)
-- ============================================================

-- E1. Quick pass/fail signals. Review values manually.
SELECT
    (SELECT COUNT(*) FROM information_schema.TABLES
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_ingestion_locks') AS has_lock_table,
    (SELECT COUNT(*) FROM information_schema.TABLES
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_ingestion_runs') AS has_run_table,
    (SELECT COUNT(*) FROM information_schema.TABLES
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_postings') AS has_job_postings,
    (SELECT COUNT(*) FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_postings'
       AND COLUMN_NAME = 'dedupe_key' AND NON_UNIQUE = 0) AS dedupe_unique_index_columns,
    (SELECT COUNT(*) FROM (
        SELECT dedupe_key FROM job_postings WHERE dedupe_key IS NOT NULL
        GROUP BY dedupe_key HAVING COUNT(*) > 1
     ) d) AS duplicate_dedupe_groups,
    (SELECT COUNT(*) FROM information_schema.TABLES
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'flyway_schema_history') AS has_flyway_history;

-- E2. If flyway_schema_history exists, check V1 status (returns zero rows when absent).
SELECT version, description, success, installed_on
FROM flyway_schema_history
WHERE version = '1'
ORDER BY installed_rank;

-- END OF READ-ONLY CHECKS
