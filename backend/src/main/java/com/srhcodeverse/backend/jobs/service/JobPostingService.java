package com.srhcodeverse.backend.jobs.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.dto.JobDtos;
import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Service
public class JobPostingService {

    private final JobPostingRepository jobPostingRepository;
    private final ObjectMapper objectMapper;

    public JobPostingService(JobPostingRepository jobPostingRepository, ObjectMapper objectMapper) {
        this.jobPostingRepository = jobPostingRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public JobDtos.JobDetail create(JobDtos.JobRequest request, User admin) {
        JobPosting job = new JobPosting();
        apply(job, request);
        job.setStatus(JobStatus.DRAFT);
        job.setCreatedBy(admin);
        return toDetail(jobPostingRepository.save(job));
    }

    @Transactional
    public JobDtos.JobDetail update(Long id, JobDtos.JobRequest request) {
        JobPosting job = require(id);
        apply(job, request);
        return toDetail(jobPostingRepository.save(job));
    }

    @Transactional
    public JobDtos.JobDetail updateStatus(Long id, JobStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Job status is required");
        }
        JobPosting job = require(id);
        if (status == JobStatus.PUBLISHED && job.getPublishedAt() == null) {
            job.setPublishedAt(LocalDateTime.now());
        }
        job.setStatus(status);
        return toDetail(jobPostingRepository.save(job));
    }

    @Transactional(readOnly = true)
    public JobDtos.JobDetail getPublished(Long id) {
        return toDetail(jobPostingRepository.findByIdAndStatus(id, JobStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found")));
    }

    @Transactional(readOnly = true)
    public JobDtos.JobDetail getForAdmin(Long id) {
        return toDetail(require(id));
    }

    @Transactional(readOnly = true)
    public JobDtos.PageResponse<JobDtos.JobSummary> search(String q, String location, String employmentType,
                                                          String workArrangement, Integer minExperience,
                                                          BigDecimal minSalary, Integer graduationYear,
                                                          String experienceCategory,
                                                          String sort, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Sort ordering = "deadline".equalsIgnoreCase(sort)
                ? Sort.by(Sort.Direction.ASC, "applicationDeadline").and(Sort.by(Sort.Direction.DESC, "createdAt"))
                : Sort.by(Sort.Direction.DESC, "createdAt");
        Pageable pageable = PageRequest.of(safePage, safeSize, ordering);

        Page<JobPosting> result = jobPostingRepository.search(
                JobStatus.PUBLISHED,
                normalize(q),
                normalize(location),
                parseEnum(EmploymentType.class, employmentType),
                parseEnum(WorkArrangement.class, workArrangement),
                minExperience,
                minSalary,
                graduationYear == null ? "" : String.valueOf(graduationYear),
                categoryFilter(experienceCategory),
                pageable);

        return JobDtos.PageResponse.of(result.map(this::toSummary));
    }

    @Transactional(readOnly = true)
    public JobDtos.PageResponse<JobDtos.JobSummary> adminList(String status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        JobStatus parsed = parseEnum(JobStatus.class, status);
        Page<JobPosting> result = parsed == null
                ? jobPostingRepository.findAll(pageable)
                : jobPostingRepository.findByStatus(parsed, pageable);
        return JobDtos.PageResponse.of(result.map(this::toSummary));
    }

    @Transactional(readOnly = true)
    public JobPosting require(Long id) {
        return jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
    }

    @Transactional(readOnly = true)
    public JobPosting requirePublished(Long id) {
        return jobPostingRepository.findByIdAndStatus(id, JobStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
    }

    public JobDtos.JobSummary toSummary(JobPosting job) {
        return new JobDtos.JobSummary(
                job.getId(), job.getTitle(), job.getCompanyName(), job.getCompanyLogoUrl(), job.getLocation(),
                job.getEmploymentType() == null ? null : job.getEmploymentType().name(),
                job.getWorkArrangement() == null ? null : job.getWorkArrangement().name(),
                job.getExperienceRequirement(), job.getExperienceCategory(),
                job.getSourceUrl(),
                job.getSalaryMin(), job.getSalaryMax(), job.getCurrency(),
                splitCsv(job.getRequiredSkills()), job.getApplicationDeadline(),
                job.getPublishedAt() != null ? job.getPublishedAt() : job.getCreatedAt(),
                job.getStatus() == null ? null : job.getStatus().name());
    }

    public JobDtos.JobDetail toDetail(JobPosting job) {
        return new JobDtos.JobDetail(
                job.getId(), job.getTitle(), job.getCompanyName(), job.getCompanyDescription(),
                job.getCompanyLogoUrl(), job.getDescription(), job.getResponsibilities(),
                splitCsv(job.getRequiredSkills()), splitCsv(job.getPreferredSkills()),
                job.getEmploymentType() == null ? null : job.getEmploymentType().name(),
                job.getWorkArrangement() == null ? null : job.getWorkArrangement().name(),
                job.getLocation(), job.getExperienceRequirement(), job.getRequiredExperienceYears(),
                job.getSalaryMin(), job.getSalaryMax(), job.getCurrency(),
                job.getEligibleEducationLevels(), parseIntList(job.getEligibleGraduationYears()),
                job.getEligibleBranches(), job.getMinCgpa(), job.getOtherCriteria(),
                job.getApplicationOpenAt(), job.getApplicationDeadline(),
                job.isResumeRequired(), job.isCoverLetterRequired(), readQuestions(job.getCustomQuestions()),
                job.getStatus() == null ? null : job.getStatus().name(),
                job.getPublishedAt() != null ? job.getPublishedAt() : job.getCreatedAt());
    }

    public static List<String> splitCsv(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .distinct()
                .toList();
    }

    private List<Integer> parseIntList(String value) {
        return splitCsv(value).stream()
                .filter(part -> part.matches("\\d{4}"))
                .map(Integer::valueOf)
                .distinct()
                .toList();
    }

    private void apply(JobPosting job, JobDtos.JobRequest r) {
        job.setTitle(r.title().trim());
        job.setCompanyName(r.companyName().trim());
        job.setCompanyDescription(r.companyDescription());
        job.setCompanyLogoUrl(r.companyLogoUrl());
        job.setDescription(r.description());
        job.setResponsibilities(r.responsibilities());
        job.setRequiredSkills(r.requiredSkills());
        job.setPreferredSkills(r.preferredSkills());
        job.setEmploymentType(r.employmentType());
        job.setWorkArrangement(r.workArrangement());
        job.setLocation(r.location());
        job.setExperienceRequirement(r.experienceRequirement());
        job.setRequiredExperienceYears(r.requiredExperienceYears());
        job.setSalaryMin(r.salaryMin());
        job.setSalaryMax(r.salaryMax());
        job.setCurrency(r.currency() == null ? null : r.currency().trim().toUpperCase(Locale.ROOT));
        job.setEligibleEducationLevels(r.eligibleEducationLevels());
        job.setEligibleGraduationYears(r.eligibleGraduationYears());
        job.setEligibleBranches(r.eligibleBranches());
        job.setMinCgpa(r.minCgpa());
        job.setOtherCriteria(r.otherCriteria());
        job.setApplicationOpenAt(r.applicationOpenAt());
        job.setApplicationDeadline(r.applicationDeadline());
        job.setMaxApplications(r.maxApplications());
        job.setResumeRequired(r.resumeRequired() == null || r.resumeRequired());
        job.setCoverLetterRequired(Boolean.TRUE.equals(r.coverLetterRequired()));
        job.setCustomQuestions(writeQuestions(r.customQuestions()));
    }

    private String writeQuestions(List<String> questions) {
        if (questions == null || questions.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(questions.stream()
                    .filter(q -> q != null && !q.isBlank())
                    .map(String::trim)
                    .toList());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid custom questions");
        }
    }

    private List<String> readQuestions(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            return objectMapper.readValue(raw, new TypeReference<List<String>>() { });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String categoryFilter(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return java.util.Set.of("FRESHER", "JUNIOR", "EXPERIENCED", "EXPERIENCE_NOT_SPECIFIED")
                .contains(normalized) ? normalized : null;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
