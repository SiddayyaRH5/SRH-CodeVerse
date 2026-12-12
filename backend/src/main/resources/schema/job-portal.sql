-- ============================================================================
-- Phase F: Student Job Portal, Job Listings & Application Management
-- Additive migration only. Safe to run on an existing database (IF NOT EXISTS).
-- Do NOT execute against production as part of this change.
-- ============================================================================

CREATE TABLE IF NOT EXISTS job_postings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL,
    company_name VARCHAR(200) NOT NULL,
    company_description TEXT NULL,
    company_logo_url VARCHAR(500) NULL,
    description TEXT NOT NULL,
    responsibilities TEXT NULL,
    required_skills TEXT NULL,
    preferred_skills TEXT NULL,
    employment_type VARCHAR(32) NOT NULL,
    work_arrangement VARCHAR(32) NOT NULL,
    location VARCHAR(200) NULL,
    experience_requirement VARCHAR(200) NULL,
    required_experience_years INT NULL,
    salary_min DECIMAL(12, 2) NULL,
    salary_max DECIMAL(12, 2) NULL,
    currency VARCHAR(8) NULL,
    eligible_education_levels TEXT NULL,
    eligible_graduation_years VARCHAR(500) NULL,
    eligible_branches TEXT NULL,
    min_cgpa DECIMAL(4, 2) NULL,
    other_criteria TEXT NULL,
    application_open_at DATETIME(6) NULL,
    application_deadline DATETIME(6) NULL,
    max_applications INT NULL,
    resume_required BIT(1) NOT NULL DEFAULT b'1',
    cover_letter_required BIT(1) NOT NULL DEFAULT b'0',
    custom_questions TEXT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    created_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    published_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_job_created_by FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_job_status ON job_postings (status);
CREATE INDEX idx_job_deadline ON job_postings (application_deadline);
CREATE INDEX idx_job_location ON job_postings (location);
CREATE INDEX idx_job_employment_type ON job_postings (employment_type);

CREATE TABLE IF NOT EXISTS student_resumes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    original_file_name VARCHAR(255) NOT NULL,
    stored_file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(128) NULL,
    size_bytes BIGINT NOT NULL,
    label VARCHAR(120) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_resume_stored_name UNIQUE (stored_file_name),
    CONSTRAINT fk_resume_student FOREIGN KEY (student_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_resume_student ON student_resumes (student_id);

CREATE TABLE IF NOT EXISTS job_applications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    job_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    resume_id BIGINT NULL,
    resume_snapshot VARCHAR(500) NULL,
    cover_letter TEXT NULL,
    answers TEXT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'APPLIED',
    recruiter_notes TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_job_application_student UNIQUE (job_id, student_id),
    CONSTRAINT fk_application_job FOREIGN KEY (job_id) REFERENCES job_postings (id),
    CONSTRAINT fk_application_student FOREIGN KEY (student_id) REFERENCES users (id),
    CONSTRAINT fk_application_resume FOREIGN KEY (resume_id) REFERENCES student_resumes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_application_job ON job_applications (job_id);
CREATE INDEX idx_application_student ON job_applications (student_id);
CREATE INDEX idx_application_status ON job_applications (status);
CREATE INDEX idx_application_job_status ON job_applications (job_id, status);

CREATE TABLE IF NOT EXISTS job_application_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    previous_status VARCHAR(32) NULL,
    new_status VARCHAR(32) NOT NULL,
    changed_by BIGINT NULL,
    public_note TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_history_application FOREIGN KEY (application_id) REFERENCES job_applications (id),
    CONSTRAINT fk_history_changed_by FOREIGN KEY (changed_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_status_history_application ON job_application_status_history (application_id);

CREATE TABLE IF NOT EXISTS job_interviews (
    id BIGINT NOT NULL AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    interview_type VARCHAR(64) NULL,
    scheduled_at DATETIME(6) NULL,
    time_zone VARCHAR(64) NULL,
    duration_minutes INT NULL,
    meeting_url VARCHAR(500) NULL,
    location VARCHAR(300) NULL,
    instructions TEXT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'SCHEDULED',
    feedback TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_interview_application FOREIGN KEY (application_id) REFERENCES job_applications (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_interview_application ON job_interviews (application_id);

CREATE TABLE IF NOT EXISTS student_career_profiles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    headline VARCHAR(200) NULL,
    phone VARCHAR(32) NULL,
    education_level VARCHAR(64) NULL,
    graduation_year INT NULL,
    branch VARCHAR(120) NULL,
    cgpa DECIMAL(4, 2) NULL,
    skills TEXT NULL,
    projects TEXT NULL,
    certifications TEXT NULL,
    internship_experience TEXT NULL,
    work_experience TEXT NULL,
    experience_years INT NULL,
    portfolio_url VARCHAR(500) NULL,
    github_url VARCHAR(500) NULL,
    linkedin_url VARCHAR(500) NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_career_profile_user UNIQUE (user_id),
    CONSTRAINT fk_career_profile_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS saved_jobs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_saved_job_student_job UNIQUE (student_id, job_id),
    CONSTRAINT fk_saved_job_student FOREIGN KEY (student_id) REFERENCES users (id),
    CONSTRAINT fk_saved_job_job FOREIGN KEY (job_id) REFERENCES job_postings (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_saved_job_student ON saved_jobs (student_id);
