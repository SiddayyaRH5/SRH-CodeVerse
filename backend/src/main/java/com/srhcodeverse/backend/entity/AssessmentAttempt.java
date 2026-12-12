package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One student attempt. Deadlines are stored and enforced server-side. */
@Entity
@Table(name = "assessment_attempts", indexes = {
        @Index(name = "idx_assessment_attempt_assessment", columnList = "assessment_id"),
        @Index(name = "idx_assessment_attempt_student", columnList = "assessment_id,student_id")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AssessmentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    @Builder.Default
    private Status status = Status.IN_PROGRESS;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    /** Authoritative deadline: min(start + duration, assessment availability end). */
    @Column(name = "deadline_at", nullable = false)
    private LocalDateTime deadlineAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "score")
    private Integer score;

    @Column(name = "total_marks")
    private Integer totalMarks;

    @Column(name = "percentage")
    private Integer percentage;

    @Column(nullable = false)
    @Builder.Default
    private Boolean passed = Boolean.FALSE;

    /** AUTO_GRADED, PENDING_MANUAL or MANUALLY_GRADED. */
    @Column(name = "grading_status", length = 24)
    private String gradingStatus;

    /** Comma-separated question ids captured at start (supports random order + history). */
    @Column(name = "question_order", columnDefinition = "TEXT")
    private String questionOrder;

    public enum Status { IN_PROGRESS, SUBMITTED, AUTO_SUBMITTED, EXPIRED, GRADED }
}
