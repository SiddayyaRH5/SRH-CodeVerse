package com.srhcodeverse.backend.jobs.entity;

import com.srhcodeverse.backend.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "job_postings", indexes = {
        @Index(name = "idx_job_status", columnList = "status"),
        @Index(name = "idx_job_deadline", columnList = "application_deadline"),
        @Index(name = "idx_job_location", columnList = "location"),
        @Index(name = "idx_job_employment_type", columnList = "employment_type")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "company_name", nullable = false, length = 200)
    private String companyName;

    @Column(name = "company_description", columnDefinition = "TEXT")
    private String companyDescription;

    @Column(name = "company_logo_url", length = 500)
    private String companyLogoUrl;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String responsibilities;

    @Column(name = "required_skills", columnDefinition = "TEXT")
    private String requiredSkills;

    @Column(name = "preferred_skills", columnDefinition = "TEXT")
    private String preferredSkills;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 32)
    private EmploymentType employmentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_arrangement", nullable = false, length = 32)
    private WorkArrangement workArrangement;

    @Column(length = 200)
    private String location;

    @Column(name = "experience_requirement", length = 200)
    private String experienceRequirement;

    @Column(name = "required_experience_years")
    private Integer requiredExperienceYears;

    @Column(name = "salary_min", precision = 12, scale = 2)
    private BigDecimal salaryMin;

    @Column(name = "salary_max", precision = 12, scale = 2)
    private BigDecimal salaryMax;

    @Column(length = 8)
    private String currency;

    @Column(name = "eligible_education_levels", columnDefinition = "TEXT")
    private String eligibleEducationLevels;

    @Column(name = "eligible_graduation_years", length = 500)
    private String eligibleGraduationYears;

    @Column(name = "eligible_branches", columnDefinition = "TEXT")
    private String eligibleBranches;

    @Column(name = "min_cgpa", precision = 4, scale = 2)
    private BigDecimal minCgpa;

    @Column(name = "other_criteria", columnDefinition = "TEXT")
    private String otherCriteria;

    @Column(name = "application_open_at")
    private LocalDateTime applicationOpenAt;

    @Column(name = "application_deadline")
    private LocalDateTime applicationDeadline;

    @Column(name = "max_applications")
    private Integer maxApplications;

    @Builder.Default
    @Column(name = "resume_required", nullable = false)
    private boolean resumeRequired = true;

    @Builder.Default
    @Column(name = "cover_letter_required", nullable = false)
    private boolean coverLetterRequired = false;

    /** JSON array of custom application question strings. */
    @Column(name = "custom_questions", columnDefinition = "TEXT")
    private String customQuestions;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private JobStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = JobStatus.DRAFT;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
