package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Assigns a trainer to manage a course in addition to its original owner.
 * Enables administrators to assign trainers to legacy platform courses too.
 */
@Entity
@Table(name = "course_trainer_assignments",
        uniqueConstraints = @UniqueConstraint(name = "uk_course_trainer_assignment", columnNames = {"course_id", "trainer_id"}),
        indexes = {
                @Index(name = "idx_cta_course", columnList = "course_id"),
                @Index(name = "idx_cta_trainer", columnList = "trainer_id")
        })
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CourseTrainerAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private User trainer;

    @Column(name = "assigned_by", length = 120)
    private String assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private LocalDateTime assignedAt;

    @PrePersist
    void onCreate() {
        if (this.assignedAt == null) {
            this.assignedAt = LocalDateTime.now();
        }
    }
}
