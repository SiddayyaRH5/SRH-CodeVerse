package com.srhcodeverse.backend.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Database-backed distributed lock row (one row per named lock). */
@Entity
@Table(name = "job_ingestion_locks")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobIngestionLock {

    @Id
    @Column(name = "lock_name", length = 64, nullable = false)
    private String lockName;

    @Column(name = "owner_id", nullable = false, length = 64)
    private String ownerId;

    @Column(name = "acquired_at", nullable = false)
    private LocalDateTime acquiredAt;

    /** After this moment the lease is considered abandoned (crash recovery). */
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
