package com.srhcodeverse.backend.jobs.dto;

import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class JobDtos {

    private JobDtos() {
    }

    public record JobRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 200) String companyName,
            String companyDescription,
            @Size(max = 500) String companyLogoUrl,
            @NotBlank String description,
            String responsibilities,
            String requiredSkills,
            String preferredSkills,
            @NotNull EmploymentType employmentType,
            @NotNull WorkArrangement workArrangement,
            @Size(max = 200) String location,
            @Size(max = 200) String experienceRequirement,
            Integer requiredExperienceYears,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            @Size(max = 8) String currency,
            String eligibleEducationLevels,
            @Size(max = 500) String eligibleGraduationYears,
            String eligibleBranches,
            BigDecimal minCgpa,
            String otherCriteria,
            LocalDateTime applicationOpenAt,
            LocalDateTime applicationDeadline,
            Integer maxApplications,
            Boolean resumeRequired,
            Boolean coverLetterRequired,
            List<String> customQuestions
    ) {
    }

    public record JobSummary(
            Long id,
            String title,
            String companyName,
            String companyLogoUrl,
            String location,
            String employmentType,
            String workArrangement,
            String experienceRequirement,
            String experienceCategory,
            String applyUrl,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            String currency,
            List<String> requiredSkills,
            LocalDateTime applicationDeadline,
            LocalDateTime postedAt,
            String status
    ) {
    }

    public record JobDetail(
            Long id,
            String title,
            String companyName,
            String companyDescription,
            String companyLogoUrl,
            String description,
            String responsibilities,
            List<String> requiredSkills,
            List<String> preferredSkills,
            String employmentType,
            String workArrangement,
            String location,
            String experienceRequirement,
            Integer requiredExperienceYears,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            String currency,
            String eligibleEducationLevels,
            List<Integer> eligibleGraduationYears,
            String eligibleBranches,
            BigDecimal minCgpa,
            String otherCriteria,
            LocalDateTime applicationOpenAt,
            LocalDateTime applicationDeadline,
            boolean resumeRequired,
            boolean coverLetterRequired,
            List<String> customQuestions,
            String status,
            LocalDateTime postedAt
    ) {
    }

    public record EligibilityCheck(String name, String status, String message) {
    }

    public record EligibilityResponse(
            String overall,
            List<EligibilityCheck> checks,
            List<String> missingSkills
    ) {
    }

    public record PageResponse<T>(
            List<T> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
        public static <T> PageResponse<T> of(org.springframework.data.domain.Page<T> page) {
            return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }

    public record SavedJobResponse(
            Long jobId,
            String title,
            String companyName,
            String location,
            LocalDateTime savedAt
    ) {
    }
}
