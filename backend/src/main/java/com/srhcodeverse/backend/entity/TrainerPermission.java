package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Granular permissions assigned to a trainer by an administrator.
 * Trainers can never modify their own permissions.
 */
@Entity
@Table(name = "trainer_permissions",
        uniqueConstraints = @UniqueConstraint(name = "uk_trainer_permission_user", columnNames = "user_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TrainerPermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Builder.Default
    @Column(name = "can_create_courses", nullable = false)
    private boolean canCreateCourses = true;

    @Builder.Default
    @Column(name = "can_publish_directly", nullable = false)
    private boolean canPublishDirectly = true;

    @Builder.Default
    @Column(name = "can_manage_jobs", nullable = false)
    private boolean canManageJobs = false;

    @Builder.Default
    @Column(name = "can_manage_announcements", nullable = false)
    private boolean canManageAnnouncements = true;

    @Builder.Default
    @Column(name = "can_manage_cohorts", nullable = false)
    private boolean canManageCohorts = true;

    @Builder.Default
    @Column(name = "can_export_students", nullable = false)
    private boolean canExportStudents = true;

    @Column(name = "updated_by", length = 120)
    private String updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist @PreUpdate
    void touch() {
        this.updatedAt = LocalDateTime.now();
    }
}
