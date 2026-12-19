package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.dto.JobDtos;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.StudentCareerProfile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Explainable, deterministic eligibility matching. Missing profile data is
 * reported as UNKNOWN, never as a failed requirement. No AI or opaque scoring.
 */
@Service
public class JobEligibilityService {

    public static final String PASS = "PASS";
    public static final String FAIL = "FAIL";
    public static final String UNKNOWN = "UNKNOWN";

    public JobDtos.EligibilityResponse evaluate(JobPosting job, StudentCareerProfile profile) {
        List<JobDtos.EligibilityCheck> checks = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        boolean anyFail = false;
        boolean anyUnknown = false;

        // Graduation year
        List<Integer> years = parseYears(job.getEligibleGraduationYears());
        if (years.isEmpty()) {
            checks.add(new JobDtos.EligibilityCheck("Graduation year", PASS, "No graduation-year restriction configured."));
        } else if (profile == null || profile.getGraduationYear() == null) {
            checks.add(new JobDtos.EligibilityCheck("Graduation year", UNKNOWN,
                    "Add your graduation year to your career profile to check this."));
            anyUnknown = true;
        } else if (years.contains(profile.getGraduationYear())) {
            checks.add(new JobDtos.EligibilityCheck("Graduation year", PASS,
                    "Your graduation year (" + profile.getGraduationYear() + ") is eligible."));
        } else {
            checks.add(new JobDtos.EligibilityCheck("Graduation year", FAIL,
                    "This job is limited to graduation years " + years + "."));
            anyFail = true;
        }

        // Branch / discipline
        List<String> branches = split(job.getEligibleBranches());
        if (branches.isEmpty()) {
            checks.add(new JobDtos.EligibilityCheck("Branch", PASS, "No branch restriction configured."));
        } else if (profile == null || isBlank(profile.getBranch())) {
            checks.add(new JobDtos.EligibilityCheck("Branch", UNKNOWN,
                    "Add your branch to your career profile to check this."));
            anyUnknown = true;
        } else if (branches.stream().anyMatch(b -> b.equalsIgnoreCase(profile.getBranch().trim())
                || profile.getBranch().toLowerCase(Locale.ROOT).contains(b.toLowerCase(Locale.ROOT)))) {
            checks.add(new JobDtos.EligibilityCheck("Branch", PASS, "Your branch is eligible."));
        } else {
            checks.add(new JobDtos.EligibilityCheck("Branch", FAIL,
                    "This job is limited to: " + String.join(", ", branches) + "."));
            anyFail = true;
        }

        // Education level
        List<String> education = split(job.getEligibleEducationLevels());
        if (education.isEmpty()) {
            checks.add(new JobDtos.EligibilityCheck("Education level", PASS, "No education-level restriction configured."));
        } else if (profile == null || isBlank(profile.getEducationLevel())) {
            checks.add(new JobDtos.EligibilityCheck("Education level", UNKNOWN,
                    "Add your education level to your career profile to check this."));
            anyUnknown = true;
        } else if (education.stream().anyMatch(e -> e.equalsIgnoreCase(profile.getEducationLevel().trim()))) {
            checks.add(new JobDtos.EligibilityCheck("Education level", PASS, "Your education level is eligible."));
        } else {
            checks.add(new JobDtos.EligibilityCheck("Education level", FAIL,
                    "This job is limited to: " + String.join(", ", education) + "."));
            anyFail = true;
        }

        // Minimum CGPA
        if (job.getMinCgpa() == null) {
            checks.add(new JobDtos.EligibilityCheck("Minimum CGPA", PASS, "No minimum CGPA configured."));
        } else if (profile == null || profile.getCgpa() == null) {
            checks.add(new JobDtos.EligibilityCheck("Minimum CGPA", UNKNOWN,
                    "Add your CGPA to your career profile to check this."));
            anyUnknown = true;
        } else if (profile.getCgpa().compareTo(job.getMinCgpa()) >= 0) {
            checks.add(new JobDtos.EligibilityCheck("Minimum CGPA", PASS,
                    "Your CGPA (" + profile.getCgpa() + ") meets the minimum of " + job.getMinCgpa() + "."));
        } else {
            checks.add(new JobDtos.EligibilityCheck("Minimum CGPA", FAIL,
                    "This job requires a minimum CGPA of " + job.getMinCgpa() + "."));
            anyFail = true;
        }

        // Required skills
        List<String> required = JobPostingService.splitCsv(job.getRequiredSkills());
        if (required.isEmpty()) {
            checks.add(new JobDtos.EligibilityCheck("Required skills", PASS, "No specific skills required."));
        } else if (profile == null || isBlank(profile.getSkills())) {
            missingSkills.addAll(required);
            checks.add(new JobDtos.EligibilityCheck("Required skills", UNKNOWN,
                    "Add your skills to your career profile to check this."));
            anyUnknown = true;
        } else {
            List<String> owned = split(profile.getSkills());
            List<String> missing = required.stream()
                    .filter(skill -> owned.stream().noneMatch(o -> o.equalsIgnoreCase(skill)))
                    .toList();
            if (missing.isEmpty()) {
                checks.add(new JobDtos.EligibilityCheck("Required skills", PASS, "You have all required skills."));
            } else {
                missingSkills.addAll(missing);
                checks.add(new JobDtos.EligibilityCheck("Required skills", FAIL,
                        "Missing required skills: " + String.join(", ", missing) + "."));
                anyFail = true;
            }
        }

        // Experience
        if (job.getRequiredExperienceYears() == null) {
            checks.add(new JobDtos.EligibilityCheck("Experience", PASS, "No specific experience requirement configured."));
        } else if (profile == null || profile.getExperienceYears() == null) {
            checks.add(new JobDtos.EligibilityCheck("Experience", UNKNOWN,
                    "Add your years of experience to your career profile to check this."));
            anyUnknown = true;
        } else if (profile.getExperienceYears() >= job.getRequiredExperienceYears()) {
            checks.add(new JobDtos.EligibilityCheck("Experience", PASS, "Your experience meets the requirement."));
        } else {
            checks.add(new JobDtos.EligibilityCheck("Experience", FAIL,
                    "This job requires at least " + job.getRequiredExperienceYears() + " year(s) of experience."));
            anyFail = true;
        }

        String overall = anyFail ? "NOT_ELIGIBLE" : anyUnknown ? "POTENTIALLY_ELIGIBLE" : "ELIGIBLE";
        return new JobDtos.EligibilityResponse(overall, checks, missingSkills);
    }

    public boolean isHardEligible(JobDtos.EligibilityResponse response) {
        return !"NOT_ELIGIBLE".equals(response.overall());
    }

    private static List<Integer> parseYears(String raw) {
        return split(raw).stream()
                .filter(part -> part.matches("\\d{4}"))
                .map(Integer::valueOf)
                .distinct()
                .toList();
    }

    private static List<String> split(String value) {
        return JobPostingService.splitCsv(value);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
