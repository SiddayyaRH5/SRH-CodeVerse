package com.srhcodeverse.backend.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "job_interviews", indexes = {
        @Index(name = "idx_interview_application", columnList = "application_id")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobInterview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private JobApplication application;

    @Column(name = "interview_type", length = 64)
    private String interviewType;

    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    @Column(name = "time_zone", length = 64)
    private String timeZone;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(name = "meeting_url", length = 500)
    private String meetingUrl;

    @Column(length = 300)
    private String location;

    @Column(columnDefinition = "TEXT")
    private String instructions;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private InterviewStatus status;

    /** Private interviewer feedback, restricted to authorized reviewers. */
    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = createdAt;
        if (status == null) status = InterviewStatus.SCHEDULED;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
