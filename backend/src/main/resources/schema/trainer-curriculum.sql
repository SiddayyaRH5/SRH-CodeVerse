-- SRH CodeVerse - Trainer curriculum: course modules and lesson module links
--
-- MANUAL MIGRATION. Not executed by the application. Never run against production
-- without review. Hibernate ddl-auto=update creates these objects in development.
--
-- Safety:
--   * Additive only. No lesson row is deleted or renamed.
--   * module_id is nullable, so existing lessons stay valid.
--   * moduleName/moduleOrder on course_lessons remain the student-facing fields and
--     are kept in sync by the application; student learning APIs are unchanged.
--   * No backfill is required: the application materializes modules lazily from
--     existing (module_name, module_order) groups when a curriculum is opened.
--
-- Rollback:
--   ALTER TABLE course_lessons DROP FOREIGN KEY fk_course_lesson_module;
--   ALTER TABLE course_lessons DROP INDEX idx_course_lesson_module;
--   ALTER TABLE course_lessons DROP COLUMN module_id;
--   DROP TABLE course_modules;

CREATE TABLE course_modules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NULL,
    module_order INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    CONSTRAINT fk_course_module_course FOREIGN KEY (course_id) REFERENCES courses (id),
    CONSTRAINT uk_course_module_order UNIQUE (course_id, module_order)
);

CREATE INDEX idx_course_module_course ON course_modules (course_id);

ALTER TABLE course_lessons ADD COLUMN module_id BIGINT NULL;
CREATE INDEX idx_course_lesson_module ON course_lessons (module_id);
ALTER TABLE course_lessons
    ADD CONSTRAINT fk_course_lesson_module FOREIGN KEY (module_id)
        REFERENCES course_modules (id) ON DELETE SET NULL;

-- Optional reviewed backfill (preserves relative module order; the application
-- also does this lazily). Uncomment only after review.
-- INSERT INTO course_modules (course_id, title, module_order, created_at)
-- SELECT course_id, module_name, rn - 1, NOW(6)
-- FROM (
--     SELECT course_id, module_name,
--            ROW_NUMBER() OVER (PARTITION BY course_id ORDER BY min_order, module_name) AS rn
--     FROM (
--         SELECT course_id, module_name, MIN(module_order) AS min_order
--         FROM course_lessons
--         GROUP BY course_id, module_name
--     ) distinct_modules
-- ) ordered_modules;
--
-- UPDATE course_lessons l
--   JOIN course_modules m ON m.course_id = l.course_id AND m.title = l.module_name
--   SET l.module_id = m.id;
--
-- UPDATE course_lessons l
--   JOIN course_modules m ON m.id = l.module_id
--   SET l.module_order = m.module_order;
