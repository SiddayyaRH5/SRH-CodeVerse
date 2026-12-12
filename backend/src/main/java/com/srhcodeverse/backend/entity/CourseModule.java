package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * A curriculum module with a stable identity, so modules can exist while empty,
 * be renamed and be reordered safely.
 *
 * The existing {@link CourseLesson#getModuleName()}/{@link CourseLesson#getModuleOrder()}
 * columns remain the student-facing representation and are kept in sync by the
 * curriculum service, so the learning APIs keep working unchanged.
 */
@Entity
@Table(name = "course_modules",
        uniqueConstraints = @UniqueConstraint(name = "uk_course_module_order", columnNames = {"course_id", "module_order"}),
        indexes = @Index(name = "idx_course_module_course", columnList = "course_id"))
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CourseModule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "module_order", nullable = false)
    private Integer moduleOrder;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
