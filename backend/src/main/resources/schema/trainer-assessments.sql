-- SRH CodeVerse - Assessments, question bank, attempts and answers
--
-- MANUAL MIGRATION. Not executed by the application. Never run against production
-- without review. Hibernate ddl-auto=update creates these tables in development.
--
-- Safety:
--   * New tables only; no existing table, column or row is modified.
--   * Attempts and answers are never cascade-deleted: archiving an assessment keeps history.
--
-- Rollback:
--   DROP TABLE assessment_answers;
--   DROP TABLE assessment_attempts;
--   DROP TABLE assessment_questions;
--   DROP TABLE question_bank_items;
--   DROP TABLE assessments;

CREATE TABLE assessments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    lesson_id BIGINT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    instructions TEXT NULL,
    duration_minutes INT NOT NULL,
    passing_marks INT NOT NULL,
    max_attempts INT NOT NULL DEFAULT 1,
    available_from DATETIME(6) NULL,
    available_until DATETIME(6) NULL,
    result_visibility VARCHAR(20) NOT NULL DEFAULT 'AFTER_SUBMISSION',
    results_released BOOLEAN NOT NULL DEFAULT FALSE,
    randomize_questions BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    CONSTRAINT fk_assessment_course FOREIGN KEY (course_id) REFERENCES courses (id),
    CONSTRAINT fk_assessment_lesson FOREIGN KEY (lesson_id) REFERENCES course_lessons (id) ON DELETE SET NULL,
    CONSTRAINT fk_assessment_creator FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL
);
CREATE INDEX idx_assessment_course ON assessments (course_id);

CREATE TABLE assessment_questions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id BIGINT NOT NULL,
    type VARCHAR(24) NOT NULL,
    prompt TEXT NOT NULL,
    options_json TEXT NULL,
    correct_answer_json TEXT NULL,
    explanation TEXT NULL,
    marks INT NOT NULL DEFAULT 1,
    negative_marks INT NOT NULL DEFAULT 0,
    difficulty VARCHAR(20) NULL,
    tags VARCHAR(255) NULL,
    display_order INT NOT NULL,
    CONSTRAINT fk_assessment_question_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id)
);
CREATE INDEX idx_assessment_question_assessment ON assessment_questions (assessment_id);

CREATE TABLE assessment_attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    attempt_number INT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'IN_PROGRESS',
    started_at DATETIME(6) NOT NULL,
    deadline_at DATETIME(6) NOT NULL,
    submitted_at DATETIME(6) NULL,
    score INT NULL,
    total_marks INT NULL,
    percentage INT NULL,
    passed BOOLEAN NOT NULL DEFAULT FALSE,
    grading_status VARCHAR(24) NULL,
    question_order TEXT NULL,
    CONSTRAINT fk_assessment_attempt_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id),
    CONSTRAINT fk_assessment_attempt_student FOREIGN KEY (student_id) REFERENCES users (id)
);
CREATE INDEX idx_assessment_attempt_assessment ON assessment_attempts (assessment_id);
CREATE INDEX idx_assessment_attempt_student ON assessment_attempts (assessment_id, student_id);

CREATE TABLE assessment_answers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    selected_options_json TEXT NULL,
    answer_text TEXT NULL,
    marked_for_review BOOLEAN NOT NULL DEFAULT FALSE,
    correct BOOLEAN NULL,
    marks_awarded INT NULL,
    feedback TEXT NULL,
    graded_by BIGINT NULL,
    graded_at DATETIME(6) NULL,
    CONSTRAINT uk_attempt_question UNIQUE (attempt_id, question_id),
    CONSTRAINT fk_assessment_answer_attempt FOREIGN KEY (attempt_id) REFERENCES assessment_attempts (id),
    CONSTRAINT fk_assessment_answer_question FOREIGN KEY (question_id) REFERENCES assessment_questions (id),
    CONSTRAINT fk_assessment_answer_grader FOREIGN KEY (graded_by) REFERENCES users (id) ON DELETE SET NULL
);
CREATE INDEX idx_assessment_answer_attempt ON assessment_answers (attempt_id);

CREATE TABLE question_bank_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    type VARCHAR(24) NOT NULL,
    prompt TEXT NOT NULL,
    options_json TEXT NULL,
    correct_answer_json TEXT NULL,
    explanation TEXT NULL,
    marks INT NOT NULL DEFAULT 1,
    negative_marks INT NOT NULL DEFAULT 0,
    difficulty VARCHAR(20) NULL,
    tags VARCHAR(255) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_question_bank_owner FOREIGN KEY (owner_id) REFERENCES users (id)
);
CREATE INDEX idx_question_bank_owner ON question_bank_items (owner_id);
