-- Additive, non-destructive MySQL 8.0+ performance indexes for SRH CodeVerse.
-- Safe to run repeatedly; uses INFORMATION_SCHEMA checks so existing tables,
-- constraints, and rows are never modified or dropped.
--
-- Staging verification: run on a staging clone first and check EXPLAIN plans
-- for /api/submissions/my, leaderboard aggregation, course filtering, problem
-- filtering, and payment order lookups.

DROP PROCEDURE IF EXISTS cv_add_index_if_missing;

DELIMITER $$

CREATE PROCEDURE cv_add_index_if_missing(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_columns TEXT
)
BEGIN
    IF EXISTS (
        SELECT 1
        FROM INFORMATION_SCHEMA.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
    ) AND NOT EXISTS (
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

-- Submissions: student history (/api/submissions/my), leaderboard aggregation, per-problem stats
CALL cv_add_index_if_missing('submissions', 'idx_submissions_student_submitted', '`student_id`, `submitted_at`');
CALL cv_add_index_if_missing('submissions', 'idx_submissions_student_status_problem', '`student_id`, `status`, `problem_id`');
CALL cv_add_index_if_missing('submissions', 'idx_submissions_problem_status', '`problem_id`, `status`');

-- Payment orders: user payment history and course revenue reconciliation
CALL cv_add_index_if_missing('payment_orders', 'idx_payment_orders_user_created', '`user_id`, `created_at`');
CALL cv_add_index_if_missing('payment_orders', 'idx_payment_orders_course_status', '`course_id`, `status`');

-- Course progress: course-level enrollment/completion lookups (uk_user_course_progress already covers user_id, course_id)
CALL cv_add_index_if_missing('course_progress', 'idx_course_progress_course', '`course_id`');

-- Problems: library filtering by difficulty and topic
CALL cv_add_index_if_missing('problems', 'idx_problems_difficulty_topic', '`difficulty`, `topic`');

-- Courses: catalog filtering by published state, type, and archive state
CALL cv_add_index_if_missing('courses', 'idx_courses_published_type_archived', '`published`, `course_type`, `archived`');

DROP PROCEDURE IF EXISTS cv_add_index_if_missing;
