package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.dto.JobDtos;
import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.StudentCareerProfile;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class JobEligibilityServiceTest {

    private final JobEligibilityService service = new JobEligibilityService();

    private JobPosting.JobPostingBuilder job() {
        return JobPosting.builder()
                .title("Software Engineer")
                .companyName("Acme")
                .description("Build software")
                .employmentType(EmploymentType.FULL_TIME)
                .workArrangement(WorkArrangement.REMOTE);
    }

    @Test
    void missingProfileDataIsUnknownNotFailure() {
        JobPosting posting = job()
                .eligibleGraduationYears("2025")
                .minCgpa(new BigDecimal("7.50"))
                .requiredSkills("Java")
                .build();

        JobDtos.EligibilityResponse result = service.evaluate(posting, null);

        assertEquals("POTENTIALLY_ELIGIBLE", result.overall());
        assertTrue(result.checks().stream().anyMatch(c -> "UNKNOWN".equals(c.status())));
        assertFalse(result.checks().stream().anyMatch(c -> "FAIL".equals(c.status())));
    }

    @Test
    void completeProfileMeetingRequirementsIsEligible() {
        StudentCareerProfile profile = StudentCareerProfile.builder()
                .graduationYear(2025)
                .branch("CSE")
                .cgpa(new BigDecimal("8.50"))
                .skills("Java, Spring Boot, React")
                .experienceYears(2)
                .build();
        JobPosting posting = job()
                .eligibleGraduationYears("2025,2026")
                .eligibleBranches("CSE, IT")
                .minCgpa(new BigDecimal("7.00"))
                .requiredSkills("Java, Spring Boot")
                .requiredExperienceYears(1)
                .build();

        assertEquals("ELIGIBLE", service.evaluate(posting, profile).overall());
    }

    @Test
    void configuredHardRequirementsFailWithExplainableReasons() {
        StudentCareerProfile profile = StudentCareerProfile.builder()
                .graduationYear(2024)
                .branch("MECH")
                .cgpa(new BigDecimal("6.00"))
                .skills("Python")
                .build();
        JobPosting posting = job()
                .eligibleGraduationYears("2025")
                .eligibleBranches("CSE")
                .minCgpa(new BigDecimal("7.50"))
                .requiredSkills("Java")
                .build();

        JobDtos.EligibilityResponse result = service.evaluate(posting, profile);

        assertEquals("NOT_ELIGIBLE", result.overall());
        assertTrue(result.missingSkills().contains("Java"));
        assertTrue(result.checks().stream().filter(c -> "FAIL".equals(c.status())).count() >= 4);
        assertFalse(service.isHardEligible(result));
    }

    @Test
    void unconfiguredCriteriaNeverReject() {
        JobPosting posting = job().build();
        StudentCareerProfile profile = StudentCareerProfile.builder().build();

        JobDtos.EligibilityResponse result = service.evaluate(posting, profile);

        assertEquals("ELIGIBLE", result.overall());
        assertTrue(result.checks().stream().allMatch(c -> "PASS".equals(c.status())));
    }
}
