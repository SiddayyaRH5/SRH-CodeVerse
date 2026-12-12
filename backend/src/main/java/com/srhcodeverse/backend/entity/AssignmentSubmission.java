package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * One attempt of a student's assignment work. Resubmissions create new rows so
 * previous attempts are never overwritten.
 */
@Entity
@Table(name = "assignment_submissions", indexes = {
        @Index(name = "idx_assignment_submission_assignment", columnList = "assignment_id"),
        @Index(name = "idx_assignment_submission_student", columnList = "assignment_id,student_id")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AssignmentSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    /** TEXT, CODE or LINK (validated against the assignment's allowed types). */
    @Column(name = "submission_type", nullable = false, length = 20)
    private String submissionType;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "code_content", columnDefinition = "TEXT")
    private String codeContent;

    @Column(name = "external_url", length = 1000)
    private String externalUrl;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    /** True when submitted after the due date (the assignment may allow it). */
    @Column(nullable = false)
    @Builder.Default
    private Boolean late = Boolean.FALSE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private Status status = Status.SUBMITTED;

    @Column(name = "marks_awarded")
    private Integer marksAwarded;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "graded_by")
    private User gradedBy;

    @Column(name = "graded_at")
    private LocalDateTime gradedAt;

    @PrePersist
    void onCreate() {
        if (submittedAt == null) submittedAt = LocalDateTime.now();
    }

    public enum Status { SUBMITTED, UNDER_REVIEW, GRADED, RESUBMISSION_REQUESTED }
}
