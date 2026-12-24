-- =============================================================================
-- KodingTree / SRH CodeVerse — Safe Forward Migration: Three-Role Architecture
-- Supported roles: ADMIN, TRAINER, STUDENT
-- Target engine:   MySQL 8.0+ (InnoDB)
--
-- IMPORTANT:
-- - ALWAYS take a verified backup before running against production.
-- - Test against a staging/restored database first.
-- - This migration preserves ALL existing user accounts, enrollments, progress,
--   submissions, certificates, and audit history.
-- - Reassigns existing ORG_ADMIN, SUPER_ADMIN, and ORGANIZATION_ADMIN users
--   to ADMIN and increments token_version so any stale JWTs carrying an
--   obsolete "role" claim are invalidated immediately.
-- - Any unexpected roles (e.g., MODERATOR, MANAGER) are flagged in read-only
--   checks and are NOT automatically promoted or deleted.
-- - Safe to run multiple times (idempotent). All statements are DML-only
--   (no implicit DDL commit in MySQL 8.0 InnoDB).
-- =============================================================================

-- 0. BEFORE snapshot (read-only).
SELECT id, name FROM roles ORDER BY name;
SELECT r.name AS role_name, COUNT(u.id) AS user_count
FROM roles r
LEFT JOIN users u ON u.role_id = r.id
GROUP BY r.name
ORDER BY r.name;

-- Preview every account currently assigned an obsolete role.
SELECT u.id, u.username, u.email, r.name AS current_role, u.token_version
FROM users u
JOIN roles r ON r.id = u.role_id
WHERE r.name IN ('SUPER_ADMIN', 'ORG_ADMIN', 'ORGANIZATION_ADMIN', 'MODERATOR', 'MANAGER')
ORDER BY r.name, u.id;

-- Optional dry-run wrapper: keep START TRANSACTION, inspect steps 3 and 5,
-- then execute COMMIT (or ROLLBACK to undo everything cleanly).
START TRANSACTION;

-- 1. Ensure the three canonical roles exist.
INSERT INTO roles (name)
SELECT 'ADMIN' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'ADMIN');

INSERT INTO roles (name)
SELECT 'TRAINER' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'TRAINER');

INSERT INTO roles (name)
SELECT 'STUDENT' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'STUDENT');

-- 2. Safely reassign existing obsolete admin-tier accounts to ADMIN and
--    invalidate old JWTs carrying obsolete role claims.
UPDATE users u
JOIN roles old_role ON old_role.id = u.role_id
JOIN roles admin_role ON admin_role.name = 'ADMIN'
SET u.role_id = admin_role.id,
    u.token_version = COALESCE(u.token_version, 0) + 1
WHERE old_role.name IN ('SUPER_ADMIN', 'ORG_ADMIN', 'ORGANIZATION_ADMIN');

-- 3. Verify zero users remain on obsolete roles before deleting lookup rows.
SELECT r.name AS obsolete_role_remaining, COUNT(u.id) AS remaining_users
FROM roles r
LEFT JOIN users u ON u.role_id = r.id
WHERE r.name NOT IN ('ADMIN', 'TRAINER', 'STUDENT')
GROUP BY r.name;

-- 4. Remove obsolete admin-tier role lookup rows ONLY when zero users reference them.
DELETE r FROM roles r
WHERE r.name IN ('SUPER_ADMIN', 'ORG_ADMIN', 'ORGANIZATION_ADMIN')
  AND NOT EXISTS (SELECT 1 FROM users u WHERE u.role_id = r.id);

-- 5. AFTER verification: expect ONLY ADMIN, TRAINER, and STUDENT.
SELECT id, name FROM roles ORDER BY name;
SELECT r.name AS role_name, COUNT(u.id) AS user_count
FROM roles r
LEFT JOIN users u ON u.role_id = r.id
GROUP BY r.name
ORDER BY r.name;

-- Confirm row counts match the BEFORE snapshot, then run:
COMMIT;
-- Or to revert during a dry run:
-- ROLLBACK;
