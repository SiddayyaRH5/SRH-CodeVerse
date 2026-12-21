package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;

import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {
	
	@Column(name = "last_solved_date")
	private java.time.LocalDate lastSolvedDate;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "forge_streak_current")
    @Builder.Default
    private Integer forgeStreakCurrent = 0;

    @Column(name = "forge_streak_longest")
    @Builder.Default
    private Integer forgeStreakLongest = 0;

    /** Incremented after password recovery or suspension so previously issued JWTs stop working. */
    @Column(name = "token_version", nullable = false)
    @Builder.Default
    private int tokenVersion = 0;

    /** ACTIVE, SUSPENDED or DEACTIVATED. Defaults to ACTIVE for existing accounts. */
    @Column(name = "account_status", length = 20, columnDefinition = "varchar(20) default 'ACTIVE'")
    @Builder.Default
    private String accountStatus = "ACTIVE";

    @Column(name = "full_name", length = 160)
    private String fullName;

    @Column(name = "phone", length = 40)
    private String phone;

    @Column(name = "headline", length = 200)
    private String headline;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.accountStatus == null || this.accountStatus.isBlank()) {
            this.accountStatus = "ACTIVE";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}