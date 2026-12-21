package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "platform_settings",
        uniqueConstraints = @UniqueConstraint(name = "uk_platform_setting_key", columnNames = "setting_key"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PlatformSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "setting_key", nullable = false, unique = true, length = 120)
    private String settingKey;

    @Column(name = "setting_value", columnDefinition = "TEXT")
    private String settingValue;

    @Builder.Default
    @Column(nullable = false, length = 64)
    private String category = "GENERAL";

    @Column(length = 500)
    private String description;

    @Column(name = "updated_by", length = 120)
    private String updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist @PreUpdate
    void touch() {
        this.updatedAt = LocalDateTime.now();
    }
}
