-- SRH CodeVerse - Automated job discovery metadata and run history
--
-- MANUAL MIGRATION. Not executed by the application. Review before production.
-- Hibernate ddl-auto=update creates these in development.
--
-- Safety:
--   * Additive only: existing job_postings rows keep working (new columns nullable,
--     dedupe_key unique but NULL for existing rows, which MySQL allows repeatedly).
--   * The new EXPIRED value is a varchar enum value; no column type changes.
--   * No JobApplication / JobApplicationStatusHistory rows are touched.
--
-- Rollback:
--   DROP TABLE job_ingestion_runs;
--   ALTER TABLE job_postings DROP INDEX uk_job_dedupe;
--   ALTER TABLE job_postings
--     DROP COLUMN source_name, DROP COLUMN source_url, DROP COLUMN external_id,
--     DROP COLUMN canonical_url, DROP COLUMN dedupe_key, DROP COLUMN discovered_at,
--     DROP COLUMN last_verified_at, DROP COLUMN expires_at, DROP COLUMN experience_level;

ALTER TABLE job_postings ADD COLUMN source_name VARCHAR(120) NULL;
ALTER TABLE job_postings ADD COLUMN source_url VARCHAR(1000) NULL;
ALTER TABLE job_postings ADD COLUMN external_id VARCHAR(200) NULL;
ALTER TABLE job_postings ADD COLUMN canonical_url VARCHAR(1000) NULL;
ALTER TABLE job_postings ADD COLUMN dedupe_key VARCHAR(64) NULL;
ALTER TABLE job_postings ADD COLUMN discovered_at DATETIME(6) NULL;
ALTER TABLE job_postings ADD COLUMN last_verified_at DATETIME(6) NULL;
ALTER TABLE job_postings ADD COLUMN expires_at DATETIME(6) NULL;
ALTER TABLE job_postings ADD COLUMN experience_level VARCHAR(50) NULL;

CREATE UNIQUE INDEX uk_job_dedupe ON job_postings (dedupe_key);
CREATE INDEX idx_job_expires ON job_postings (status, expires_at);
CREATE INDEX idx_job_discovered ON job_postings (discovered_at);

CREATE TABLE job_ingestion_runs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL,
    trigger_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'RUNNING',
    started_at DATETIME(6) NOT NULL,
    finished_at DATETIME(6) NULL,
    discovered INT NOT NULL DEFAULT 0,
    published INT NOT NULL DEFAULT 0,
    duplicates INT NOT NULL DEFAULT 0,
    rejected INT NOT NULL DEFAULT 0,
    expired INT NOT NULL DEFAULT 0,
    error_message TEXT NULL,
    source_stats_json TEXT NULL,
    CONSTRAINT uk_ingestion_run_id UNIQUE (run_id)
);
CREATE INDEX idx_ingestion_run_started ON job_ingestion_runs (started_at);
CREATE INDEX idx_ingestion_run_status ON job_ingestion_runs (status);

-- ---------------------------------------------------------------------------
-- Phase B additions: verification result and the distributed ingestion lock
-- ---------------------------------------------------------------------------
ALTER TABLE job_postings ADD COLUMN last_verification_result VARCHAR(20) NULL;
CREATE INDEX idx_job_verified ON job_postings (last_verified_at);

CREATE TABLE job_ingestion_locks (
    lock_name VARCHAR(64) NOT NULL PRIMARY KEY,
    owner_id VARCHAR(64) NOT NULL,
    acquired_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL
);

-- Additional rollback:
--   DROP TABLE job_ingestion_locks;
--   ALTER TABLE job_postings DROP INDEX idx_job_verified;
--   ALTER TABLE job_postings DROP COLUMN last_verification_result;
-- Experience category for Fresher/Junior filtering (derived from employer-provided data).
ALTER TABLE job_postings ADD COLUMN experience_category VARCHAR(32) NULL;
CREATE INDEX idx_job_experience_category ON job_postings (experience_category);
-- Rollback: ALTER TABLE job_postings DROP INDEX idx_job_experience_category; ALTER TABLE job_postings DROP COLUMN experience_category;
