package com.srhcodeverse.backend.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Execution history of an automated or manual job ingestion run. */
@Entity
@Table(name = "job_ingestion_runs", indexes = {
        @Index(name = "idx_ingestion_run_started", columnList = "started_at"),
        @Index(name = "idx_ingestion_run_status", columnList = "status")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobIngestionRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, unique = true, length = 64)
    private String runId;

    /** SCHEDULED or MANUAL. */
    @Column(nullable = false, length = 20)
    private String triggerType;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "RUNNING";

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Builder.Default private int discovered = 0;
    @Builder.Default private int published = 0;
    @Builder.Default private int duplicates = 0;
    @Builder.Default private int rejected = 0;
    @Builder.Default private int expired = 0;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /** JSON array of per-source results (name, discovered, published, duplicates, rejected, error). */
    @Column(name = "source_stats_json", columnDefinition = "TEXT")
    private String sourceStatsJson;
}
