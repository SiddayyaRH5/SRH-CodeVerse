package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Append-only grading history for an assignment submission. */
@Entity
@Table(name = "assignment_grade_records",
        indexes = @Index(name = "idx_assignment_grade_submission", columnList = "submission_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AssignmentGradeRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false)
    private AssignmentSubmission submission;

    @Column(name = "marks_awarded")
    private Integer marksAwarded;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Column(length = 30)
    private String status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "graded_by")
    private User gradedBy;

    @Column(name = "graded_at", nullable = false)
    private LocalDateTime gradedAt;
}
