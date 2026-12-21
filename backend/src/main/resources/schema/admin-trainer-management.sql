-- Additive, non-destructive MySQL 8.0+ migration schema for Admin & Trainer Management.
-- Replaces MariaDB-only `ADD COLUMN IF NOT EXISTS` syntax with idempotent
-- INFORMATION_SCHEMA checks so this script runs cleanly on MySQL 8.0 (e.g. Aiven).
-- Safe to run repeatedly alongside Hibernate ddl-auto=update; preserves all existing rows.

DROP PROCEDURE IF EXISTS kt_add_column_if_missing;
DROP PROCEDURE IF EXISTS kt_add_index_if_missing;

DELIMITER $$

CREATE PROCEDURE kt_add_column_if_missing(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND COLUMN_NAME = p_column
    ) THEN
        SET @sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END $$

CREATE PROCEDURE kt_add_index_if_missing(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_columns TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM INFORMATION_SCHEMA.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND INDEX_NAME = p_index
    ) THEN
        SET @sql = CONCAT('ALTER TABLE `', p_table, '` ADD INDEX `', p_index, '` (', p_columns, ')');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END $$

DELIMITER ;

-- Users extensions
CALL kt_add_column_if_missing('users', 'account_status', "VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'");
CALL kt_add_column_if_missing('users', 'full_name', 'VARCHAR(160) NULL');
CALL kt_add_column_if_missing('users', 'phone', 'VARCHAR(40) NULL');
CALL kt_add_column_if_missing('users', 'headline', 'VARCHAR(200) NULL');
CALL kt_add_column_if_missing('users', 'updated_at', 'DATETIME NULL');

-- Courses extensions
CALL kt_add_column_if_missing('courses', 'language', "VARCHAR(64) NOT NULL DEFAULT 'English'");
CALL kt_add_column_if_missing('courses', 'tags', 'TEXT NULL');
CALL kt_add_column_if_missing('courses', 'approval_status', "VARCHAR(24) NOT NULL DEFAULT 'APPROVED'");
CALL kt_add_column_if_missing('courses', 'review_note', 'TEXT NULL');
CALL kt_add_column_if_missing('courses', 'reviewed_by', 'VARCHAR(120) NULL');
CALL kt_add_column_if_missing('courses', 'reviewed_at', 'DATETIME NULL');
CALL kt_add_column_if_missing('courses', 'featured_popular', 'BOOLEAN NOT NULL DEFAULT FALSE');

-- Course lessons video metadata extensions
CALL kt_add_column_if_missing('course_lessons', 'video_provider', 'VARCHAR(24) NULL');
CALL kt_add_column_if_missing('course_lessons', 'video_duration_seconds', 'INT NULL');
CALL kt_add_column_if_missing('course_lessons', 'video_thumbnail_url', 'VARCHAR(1000) NULL');
CALL kt_add_column_if_missing('course_lessons', 'video_object_key', 'VARCHAR(500) NULL');

-- Announcements course scoping extension
CALL kt_add_column_if_missing('announcements', 'course_slug', 'VARCHAR(255) NULL');

-- Indexes for admin/trainer query performance
CALL kt_add_index_if_missing('users', 'idx_users_account_status', '`account_status`');
CALL kt_add_index_if_missing('courses', 'idx_courses_approval_status', '`approval_status`');
CALL kt_add_index_if_missing('announcements', 'idx_announcement_course_slug', '`course_slug`');

CREATE TABLE IF NOT EXISTS trainer_permissions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  can_create_courses BOOLEAN NOT NULL DEFAULT TRUE,
  can_publish_directly BOOLEAN NOT NULL DEFAULT TRUE,
  can_manage_jobs BOOLEAN NOT NULL DEFAULT FALSE,
  can_manage_announcements BOOLEAN NOT NULL DEFAULT TRUE,
  can_manage_cohorts BOOLEAN NOT NULL DEFAULT TRUE,
  can_export_students BOOLEAN NOT NULL DEFAULT TRUE,
  updated_by VARCHAR(120) NULL,
  updated_at DATETIME NULL,
  CONSTRAINT uk_trainer_permission_user UNIQUE (user_id),
  CONSTRAINT fk_trainer_perm_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS course_trainer_assignments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  course_id BIGINT NOT NULL,
  trainer_id BIGINT NOT NULL,
  assigned_by VARCHAR(120) NULL,
  assigned_at DATETIME NOT NULL,
  CONSTRAINT uk_course_trainer_assignment UNIQUE (course_id, trainer_id),
  INDEX idx_cta_course (course_id),
  INDEX idx_cta_trainer (trainer_id),
  CONSTRAINT fk_cta_course FOREIGN KEY (course_id) REFERENCES courses(id),
  CONSTRAINT fk_cta_trainer FOREIGN KEY (trainer_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS trainer_invitations (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(255) NOT NULL,
  full_name VARCHAR(160) NULL,
  token_hash VARCHAR(128) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  invited_by VARCHAR(120) NOT NULL,
  note TEXT NULL,
  expires_at DATETIME NOT NULL,
  accepted_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  CONSTRAINT uk_trainer_invite_hash UNIQUE (token_hash),
  INDEX idx_trainer_invite_email (email),
  INDEX idx_trainer_invite_status (status)
);

CREATE TABLE IF NOT EXISTS companies (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(200) NOT NULL,
  slug VARCHAR(220) NOT NULL,
  website VARCHAR(500) NULL,
  logo_url VARCHAR(1000) NULL,
  industry VARCHAR(120) NULL,
  location VARCHAR(200) NULL,
  description TEXT NULL,
  verified BOOLEAN NOT NULL DEFAULT FALSE,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NULL,
  CONSTRAINT uk_company_slug UNIQUE (slug)
);

CREATE TABLE IF NOT EXISTS job_categories (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  slug VARCHAR(140) NOT NULL,
  description TEXT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL,
  CONSTRAINT uk_job_category_slug UNIQUE (slug)
);

CREATE TABLE IF NOT EXISTS course_categories (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  slug VARCHAR(140) NOT NULL,
  description TEXT NULL,
  display_order INT NOT NULL DEFAULT 0,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL,
  CONSTRAINT uk_course_category_slug UNIQUE (slug)
);

CREATE TABLE IF NOT EXISTS cohorts (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  course_id BIGINT NOT NULL,
  name VARCHAR(160) NOT NULL,
  code VARCHAR(64) NOT NULL,
  trainer_id BIGINT NULL,
  start_date DATE NULL,
  end_date DATE NULL,
  capacity INT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'UPCOMING',
  created_at DATETIME NOT NULL,
  CONSTRAINT uk_cohort_course_code UNIQUE (course_id, code),
  INDEX idx_cohort_course (course_id),
  CONSTRAINT fk_cohort_course FOREIGN KEY (course_id) REFERENCES courses(id),
  CONSTRAINT fk_cohort_trainer FOREIGN KEY (trainer_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS cohort_enrollments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  cohort_id BIGINT NOT NULL,
  student_id BIGINT NOT NULL,
  enrolled_at DATETIME NOT NULL,
  CONSTRAINT uk_cohort_student UNIQUE (cohort_id, student_id),
  INDEX idx_cohort_enrollment_student (student_id),
  CONSTRAINT fk_ce_cohort FOREIGN KEY (cohort_id) REFERENCES cohorts(id),
  CONSTRAINT fk_ce_student FOREIGN KEY (student_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS platform_settings (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  setting_key VARCHAR(120) NOT NULL,
  setting_value TEXT NULL,
  category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
  description VARCHAR(500) NULL,
  updated_by VARCHAR(120) NULL,
  updated_at DATETIME NULL,
  CONSTRAINT uk_platform_setting_key UNIQUE (setting_key)
);

-- Clean up temporary helper procedures
DROP PROCEDURE IF EXISTS kt_add_column_if_missing;
DROP PROCEDURE IF EXISTS kt_add_index_if_missing;
