package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * A request to become a trainer. Submitting one creates no account and grants no
 * permissions: an administrator must approve it first, and only then is the
 * {@link User} created with the TRAINER role.
 *
 * The password is stored hashed (BCrypt) so the account can be created on approval,
 * and is never returned by any API response.
 */
@Entity
@Table(name = "trainer_applications",
        indexes = @Index(name = "idx_trainer_application_status", columnList = "status"))
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrainerApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false, length = 30)
    private String username;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(length = 200)
    private String professionalHeadline;

    @Column(columnDefinition = "TEXT")
    private String biography;

    @Column(columnDefinition = "TEXT")
    private String areasOfExpertise;

    @Column(columnDefinition = "TEXT")
    private String teachingExperience;

    @Column(columnDefinition = "TEXT")
    private String qualifications;

    @Column(length = 500)
    private String linkedinUrl;

    @Column(length = 500)
    private String githubUrl;

    @Column(length = 500)
    private String portfolioUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private TrainerApplicationStatus status = TrainerApplicationStatus.PENDING_APPROVAL;

    @Column(columnDefinition = "TEXT")
    private String reviewNote;

    @Column(length = 100)
    private String reviewedBy;

    private LocalDateTime reviewedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = TrainerApplicationStatus.PENDING_APPROVAL;
        }
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
