-- SRH CodeVerse - Trainer course ownership and archive flags
--
-- MANUAL MIGRATION. This script is NOT executed by the application and must NEVER
-- be run against production without review. The project has no Flyway/Liquibase;
-- Hibernate ddl-auto=update creates these columns automatically in development.
-- Apply this file only to a reviewed database, and only if the columns are missing.
--
-- Safety:
--   * Additive only: no column is dropped or renamed and no row is deleted.
--   * Existing courses keep owner_id = NULL and archived = FALSE, so they behave
--     exactly as before: visible in the marketplace and manageable by admins.
--   * owner_id is intentionally NOT backfilled. Assigning legacy courses to a
--     trainer must be an explicit, reviewed decision (see the example below).

ALTER TABLE courses ADD COLUMN owner_id BIGINT NULL;
ALTER TABLE courses ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_course_owner ON courses (owner_id);

ALTER TABLE courses
    ADD CONSTRAINT fk_course_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE SET NULL;

-- Optional, manual backfill example (run only after an explicit decision):
-- UPDATE courses c
--   JOIN users u ON u.username = 'trainer_username'
--   SET c.owner_id = u.id
--   WHERE c.slug = 'course-slug';
