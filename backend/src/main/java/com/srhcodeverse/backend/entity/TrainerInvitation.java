package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Administrator-issued trainer invitation. Stores only the SHA-256 hash of
 * the invite token, never the raw token value.
 */
@Entity
@Table(name = "trainer_invitations",
        indexes = {
                @Index(name = "idx_trainer_invite_email", columnList = "email"),
                @Index(name = "idx_trainer_invite_status", columnList = "status")
        })
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TrainerInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "full_name", length = 160)
    private String fullName;

    @Column(name = "token_hash", nullable = false, unique = true, length = 128)
    private String tokenHash;

    /** PENDING, ACCEPTED, REVOKED or EXPIRED. */
    @Builder.Default
    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "invited_by", nullable = false, length = 120)
    private String invitedBy;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
