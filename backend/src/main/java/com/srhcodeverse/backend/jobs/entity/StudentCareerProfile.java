package com.srhcodeverse.backend.jobs.entity;

import com.srhcodeverse.backend.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Career-specific student profile. Kept separate from {@link User} so the core
 * account entity is not overloaded with optional career data.
 */
@Entity
@Table(name = "student_career_profiles")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class StudentCareerProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(length = 200)
    private String headline;

    @Column(length = 32)
    private String phone;

    @Column(name = "education_level", length = 64)
    private String educationLevel;

    @Column(name = "graduation_year")
    private Integer graduationYear;

    @Column(length = 120)
    private String branch;

    @Column(precision = 4, scale = 2)
    private BigDecimal cgpa;

    @Column(columnDefinition = "TEXT")
    private String skills;

    @Column(columnDefinition = "TEXT")
    private String projects;

    @Column(columnDefinition = "TEXT")
    private String certifications;

    @Column(name = "internship_experience", columnDefinition = "TEXT")
    private String internshipExperience;

    @Column(name = "work_experience", columnDefinition = "TEXT")
    private String workExperience;

    @Column(name = "experience_years")
    private Integer experienceYears;

    @Column(name = "portfolio_url", length = 500)
    private String portfolioUrl;

    @Column(name = "github_url", length = 500)
    private String githubUrl;

    @Column(name = "linkedin_url", length = 500)
    private String linkedinUrl;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
