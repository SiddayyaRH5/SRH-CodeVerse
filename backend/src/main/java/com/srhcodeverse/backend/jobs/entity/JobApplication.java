package com.srhcodeverse.backend.jobs.entity;

import com.srhcodeverse.backend.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "job_applications",
        uniqueConstraints = @UniqueConstraint(name = "uk_job_application_student", columnNames = {"job_id", "student_id"}),
        indexes = {
                @Index(name = "idx_application_job", columnList = "job_id"),
                @Index(name = "idx_application_student", columnList = "student_id"),
                @Index(name = "idx_application_status", columnList = "status"),
                @Index(name = "idx_application_job_status", columnList = "job_id, status")
        })
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    private JobPosting job;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_id")
    private StudentResume resume;

    /** Immutable display snapshot of the resume chosen at apply time. */
    @Column(name = "resume_snapshot", length = 500)
    private String resumeSnapshot;

    @Column(name = "cover_letter", columnDefinition = "TEXT")
    private String coverLetter;

    /** JSON object mapping question -> answer. */
    @Column(columnDefinition = "TEXT")
    private String answers;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ApplicationStatus status;

    /** Private to authorized reviewers; never returned to students. */
    @Column(name = "recruiter_notes", columnDefinition = "TEXT")
    private String recruiterNotes;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = createdAt;
        if (status == null) status = ApplicationStatus.APPLIED;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
