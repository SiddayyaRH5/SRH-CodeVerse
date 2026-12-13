package com.srhcodeverse.backend.jobs.controller;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.dto.ApplicationDtos;
import com.srhcodeverse.backend.jobs.dto.JobDtos;
import com.srhcodeverse.backend.jobs.dto.StudentDtos;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.repository.StudentCareerProfileRepository;
import com.srhcodeverse.backend.jobs.service.*;
import com.srhcodeverse.backend.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Student-facing job discovery and application endpoints. Read access is open
 * to any authenticated user; applying and career data require a STUDENT role.
 */
@RestController
@RequestMapping("/api")
public class JobPortalController {

    private final JobPostingService jobPostingService;
    private final JobApplicationService applicationService;
    private final JobEligibilityService eligibilityService;
    private final SavedJobService savedJobService;
    private final StudentCareerProfileRepository profileRepository;
    private final UserRepository userRepository;

    public JobPortalController(JobPostingService jobPostingService, JobApplicationService applicationService,
                               JobEligibilityService eligibilityService, SavedJobService savedJobService,
                               StudentCareerProfileRepository profileRepository, UserRepository userRepository) {
        this.jobPostingService = jobPostingService;
        this.applicationService = applicationService;
        this.eligibilityService = eligibilityService;
        this.savedJobService = savedJobService;
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/jobs")
    public JobDtos.PageResponse<JobDtos.JobSummary> listJobs(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String workArrangement,
            @RequestParam(required = false) Integer minExperience,
            @RequestParam(required = false) BigDecimal minSalary,
            @RequestParam(required = false) Integer graduationYear,
            @RequestParam(required = false) String experienceCategory,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return jobPostingService.search(q, location, employmentType, workArrangement, minExperience,
                minSalary, graduationYear, experienceCategory, sort, page, size);
    }

    @GetMapping("/jobs/{jobId}")
    public JobDtos.JobDetail getJob(@PathVariable Long jobId) {
        return jobPostingService.getPublished(jobId);
    }

    @GetMapping("/jobs/{jobId}/eligibility")
    @PreAuthorize("hasRole('STUDENT')")
    public JobDtos.EligibilityResponse eligibility(@PathVariable Long jobId, Authentication authentication) {
        JobPosting job = jobPostingService.requirePublished(jobId);
        User student = user(authentication);
        return eligibilityService.evaluate(job, profileRepository.findByUser(student).orElse(null));
    }

    @PostMapping("/jobs/{jobId}/applications")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ApplicationDtos.ApplicationDetail> apply(
            @PathVariable Long jobId,
            @Valid @RequestBody ApplicationDtos.ApplyRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(applicationService.apply(jobId, request, authentication.getName()));
    }

    @GetMapping("/student/job-applications")
    @PreAuthorize("hasRole('STUDENT')")
    public List<ApplicationDtos.ApplicationSummary> myApplications(Authentication authentication) {
        return applicationService.myApplications(authentication.getName());
    }

    @GetMapping("/student/job-applications/{applicationId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ApplicationDtos.ApplicationDetail myApplication(@PathVariable Long applicationId,
                                                           Authentication authentication) {
        return applicationService.myApplication(applicationId, authentication.getName());
    }

    @PatchMapping("/student/job-applications/{applicationId}/withdraw")
    @PreAuthorize("hasRole('STUDENT')")
    public ApplicationDtos.ApplicationDetail withdraw(@PathVariable Long applicationId,
                                                      @RequestBody(required = false) Map<String, String> body,
                                                      Authentication authentication) {
        String note = body == null ? null : body.get("note");
        return applicationService.withdraw(applicationId, authentication.getName(), note);
    }

    @GetMapping("/student/job-dashboard")
    @PreAuthorize("hasRole('STUDENT')")
    public StudentDtos.CareerDashboard dashboard(Authentication authentication) {
        return applicationService.dashboard(authentication.getName());
    }

    @GetMapping("/student/saved-jobs")
    @PreAuthorize("hasRole('STUDENT')")
    public List<JobDtos.SavedJobResponse> savedJobs(Authentication authentication) {
        return savedJobService.list(authentication.getName());
    }

    @PostMapping("/student/saved-jobs/{jobId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> saveJob(@PathVariable Long jobId, Authentication authentication) {
        savedJobService.save(authentication.getName(), jobId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/student/saved-jobs/{jobId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> removeSavedJob(@PathVariable Long jobId, Authentication authentication) {
        savedJobService.remove(authentication.getName(), jobId);
        return ResponseEntity.noContent().build();
    }

    private User user(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"));
    }
}
