-- SRH CodeVerse email OTP verification (Phase 2).
-- Additive only: do not edit or re-run against an already-migrated database.
-- Apply once to Aiven MySQL before deploying the OTP-enabled backend.

CREATE TABLE IF NOT EXISTS otp_challenges (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(320) NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    username VARCHAR(30) NULL,
    password_hash VARCHAR(255) NULL,
    attempts INT NOT NULL DEFAULT 0,
    sends_count INT NOT NULL DEFAULT 1,
    created_at DATETIME(6) NOT NULL,
    last_sent_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_otp_lookup (email, purpose, consumed_at),
    KEY idx_otp_expiry (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Only one active challenge per email and purpose. Invalidated/consumed rows
-- have consumed_at set and are excluded by the generated column below.
ALTER TABLE otp_challenges
    ADD COLUMN active_flag TINYINT GENERATED ALWAYS AS (CASE WHEN consumed_at IS NULL THEN 1 ELSE NULL END) STORED;

ALTER TABLE otp_challenges
    ADD UNIQUE KEY uq_otp_active (email, purpose, active_flag);

-- Existing users keep version 0, so all currently issued JWTs remain valid.
-- Password recovery increments this value to invalidate older tokens.
ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;
