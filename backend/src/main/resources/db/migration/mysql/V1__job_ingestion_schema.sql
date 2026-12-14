-- V1__job_ingestion_schema.sql
-- Automated job ingestion schema (locks, run history, dedupe guard).
--
-- Scope: the verified L1-L5 ingestion/distributed-lock implementation.
-- Engine: MySQL 8.4 / InnoDB. Timestamps use DATETIME(6) to preserve the
-- microsecond precision required by the database-clock lease decisions.
--
-- This migration is intentionally explicit. It does NOT drop or rewrite
-- existing data. The job_postings.dedupe_key unique index is created only when
-- the table exists and the index is absent; if duplicate non-NULL dedupe_key
-- values exist, CREATE UNIQUE INDEX will fail and the migration will stop
-- (no silent data change).

CREATE TABLE IF NOT EXISTS job_ingestion_locks (
    lock_name   VARCHAR(64)  NOT NULL,
    owner_id    VARCHAR(64)  NOT NULL,
    acquired_at DATETIME(6)  NOT NULL,
    expires_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (lock_name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS job_ingestion_runs (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    run_id            VARCHAR(64)  NOT NULL,
    trigger_type      VARCHAR(20)  NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'RUNNING',
    started_at        DATETIME(6)  NOT NULL,
    finished_at       DATETIME(6)  NULL,
    discovered        INT          NOT NULL DEFAULT 0,
    published         INT          NOT NULL DEFAULT 0,
    duplicates        INT          NOT NULL DEFAULT 0,
    rejected          INT          NOT NULL DEFAULT 0,
    expired           INT          NOT NULL DEFAULT 0,
    error_message     TEXT         NULL,
    source_stats_json TEXT         NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_ingestion_run_id UNIQUE (run_id)
) ENGINE=InnoDB;

-- Indexes declared by JobIngestionRun (@Table indexes). Guarded for rerunnable
-- adoption checks on non-Flyway-managed environments; Flyway history prevents
-- normal re-execution.
SET @idx_exists = (
    SELECT COUNT(1) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'job_ingestion_runs' AND index_name = 'idx_ingestion_run_started'
);
SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_ingestion_run_started ON job_ingestion_runs (started_at)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists = (
    SELECT COUNT(1) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'job_ingestion_runs' AND index_name = 'idx_ingestion_run_status'
);
SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_ingestion_run_status ON job_ingestion_runs (status)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Dedupe guard required by L1-L5 protected writes (findByDedupeKeyForUpdate +
-- unique dedupe_key). Only applied when job_postings already exists; on a fresh
-- database Hibernate/full-schema migration may create job_postings later. The
-- unique index MUST exist before ingestion is enabled in production.
-- We detect any existing unique index on dedupe_key (name may differ when
-- created by Hibernate's ddl-auto) to avoid duplicate-index failures.
SET @table_exists = (
    SELECT COUNT(1) FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'job_postings'
);
SET @idx_exists = (
    SELECT COUNT(1) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'job_postings'
      AND column_name = 'dedupe_key' AND non_unique = 0
);
SET @sql = IF(@table_exists > 0 AND @idx_exists = 0,
    'CREATE UNIQUE INDEX uk_job_dedupe ON job_postings (dedupe_key)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
