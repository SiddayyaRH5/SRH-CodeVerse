package com.srhcodeverse.backend.jobs.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class StudentDtos {

    private StudentDtos() {
    }

    public record ResumeResponse(
            Long id,
            String label,
            String originalFileName,
            String contentType,
            long sizeBytes,
            LocalDateTime createdAt
    ) {
    }

    public record CareerProfileRequest(
            String headline,
            String phone,
            String educationLevel,
            Integer graduationYear,
            String branch,
            BigDecimal cgpa,
            String skills,
            String projects,
            String certifications,
            String internshipExperience,
            String workExperience,
            Integer experienceYears,
            String portfolioUrl,
            String githubUrl,
            String linkedinUrl
    ) {
    }

    public record CareerProfileResponse(
            Long id,
            String headline,
            String phone,
            String educationLevel,
            Integer graduationYear,
            String branch,
            BigDecimal cgpa,
            String skills,
            String projects,
            String certifications,
            String internshipExperience,
            String workExperience,
            Integer experienceYears,
            String portfolioUrl,
            String githubUrl,
            String linkedinUrl,
            int completionPercent,
            LocalDateTime updatedAt
    ) {
    }

    public record CareerDashboard(
            long totalApplications,
            long underReview,
            long shortlisted,
            long interviewsScheduled,
            long selected,
            long rejected,
            List<ApplicationDtos.ApplicationSummary> recent
    ) {
    }
}
