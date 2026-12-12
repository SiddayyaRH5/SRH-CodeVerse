-- SRH CodeVerse - Trainer assignments, submissions and grading history
--
-- MANUAL MIGRATION. Not executed by the application. Never run against production
-- without review. Hibernate ddl-auto=update creates these tables in development.
--
-- Safety:
--   * New tables only: no existing table, column or row is modified.
--   * Student progress, payments, certificates and problem submissions are untouched.
--   * The existing "submissions" table (problem-based code submissions) is NOT reused
--     or altered; assignment work has its own tables.
--
-- Rollback:
--   DROP TABLE assignment_grade_records;
--   DROP TABLE assignment_submissions;
--   DROP TABLE assignments;

CREATE TABLE assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    lesson_id BIGINT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    instructions TEXT NULL,
    max_marks INT NOT NULL,
    passing_marks INT NOT NULL,
    start_at DATETIME(6) NULL,
    due_at DATETIME(6) NULL,
    late_submission_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    allowed_submission_types VARCHAR(100) NOT NULL DEFAULT 'TEXT,CODE,LINK',
    resource_references TEXT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    max_attempts INT NOT NULL DEFAULT 1,
    created_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    CONSTRAINT fk_assignment_course FOREIGN KEY (course_id) REFERENCES courses (id),
    CONSTRAINT fk_assignment_lesson FOREIGN KEY (lesson_id) REFERENCES course_lessons (id) ON DELETE SET NULL,
    CONSTRAINT fk_assignment_creator FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL
);
CREATE INDEX idx_assignment_course ON assignments (course_id);
CREATE INDEX idx_assignment_course_status ON assignments (course_id, status);

CREATE TABLE assignment_submissions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assignment_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    attempt_number INT NOT NULL,
    submission_type VARCHAR(20) NOT NULL,
    content TEXT NULL,
    code_content TEXT NULL,
    external_url VARCHAR(1000) NULL,
    submitted_at DATETIME(6) NOT NULL,
    late BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    marks_awarded INT NULL,
    feedback TEXT NULL,
    graded_by BIGINT NULL,
    graded_at DATETIME(6) NULL,
    CONSTRAINT fk_assignment_submission_assignment FOREIGN KEY (assignment_id) REFERENCES assignments (id),
    CONSTRAINT fk_assignment_submission_student FOREIGN KEY (student_id) REFERENCES users (id),
    CONSTRAINT fk_assignment_submission_grader FOREIGN KEY (graded_by) REFERENCES users (id) ON DELETE SET NULL
);
CREATE INDEX idx_assignment_submission_assignment ON assignment_submissions (assignment_id);
CREATE INDEX idx_assignment_submission_student ON assignment_submissions (assignment_id, student_id);

CREATE TABLE assignment_grade_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT NOT NULL,
    marks_awarded INT NULL,
    feedback TEXT NULL,
    status VARCHAR(30) NULL,
    graded_by BIGINT NULL,
    graded_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_assignment_grade_submission FOREIGN KEY (submission_id) REFERENCES assignment_submissions (id),
    CONSTRAINT fk_assignment_grade_grader FOREIGN KEY (graded_by) REFERENCES users (id) ON DELETE SET NULL
);
CREATE INDEX idx_assignment_grade_submission ON assignment_grade_records (submission_id);
