package com.srhcodeverse.backend.jobs.controller;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.dto.ApplicationDtos;
import com.srhcodeverse.backend.jobs.dto.JobDtos;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.service.JobApplicationService;
import com.srhcodeverse.backend.jobs.service.JobPostingService;
import com.srhcodeverse.backend.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Map;

/**
 * Administrator-managed job and application management. Trainers are
 * intentionally excluded. Recruiter-specific access stays disabled until an
 * approved recruiter role exists.
 */
@RestController
@RequestMapping("/api/admin/jobs")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','ORG_ADMIN')")
public class AdminJobController {

    private final JobPostingService jobPostingService;
    private final JobApplicationService applicationService;
    private final UserRepository userRepository;

    public AdminJobController(JobPostingService jobPostingService, JobApplicationService applicationService,
                              UserRepository userRepository) {
        this.jobPostingService = jobPostingService;
        this.applicationService = applicationService;
        this.userRepository = userRepository;
    }

    @GetMapping
    public JobDtos.PageResponse<JobDtos.JobSummary> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return jobPostingService.adminList(status, page, size);
    }

    @PostMapping
    public ResponseEntity<JobDtos.JobDetail> create(@Valid @RequestBody JobDtos.JobRequest request,
                                                    Authentication authentication) {
        JobDtos.JobDetail created = jobPostingService.create(request, admin(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{jobId}")
    public JobDtos.JobDetail get(@PathVariable Long jobId) {
        return jobPostingService.getForAdmin(jobId);
    }

    @PutMapping("/{jobId}")
    public JobDtos.JobDetail update(@PathVariable Long jobId,
                                   @Valid @RequestBody JobDtos.JobRequest request) {
        return jobPostingService.update(jobId, request);
    }

    @PatchMapping("/{jobId}/status")
    public JobDtos.JobDetail updateStatus(@PathVariable Long jobId, @RequestBody Map<String, String> body) {
        String raw = body == null ? null : body.get("status");
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Job status is required");
        }
        JobStatus status;
        try {
            status = JobStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown job status: " + raw);
        }
        return jobPostingService.updateStatus(jobId, status);
    }

    @GetMapping("/{jobId}/applications")
    public JobDtos.PageResponse<ApplicationDtos.ApplicationSummary> applications(
            @PathVariable Long jobId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return applicationService.adminList(jobId, status, q, page, size);
    }

    @GetMapping("/{jobId}/applications/{applicationId}")
    public ApplicationDtos.ApplicationDetail application(@PathVariable Long jobId,
                                                         @PathVariable Long applicationId,
                                                         Authentication authentication) {
        return applicationService.adminDetail(jobId, applicationId, authentication.getName());
    }

    @PatchMapping("/{jobId}/applications/{applicationId}/status")
    public ApplicationDtos.ApplicationDetail updateApplicationStatus(
            @PathVariable Long jobId,
            @PathVariable Long applicationId,
            @Valid @RequestBody ApplicationDtos.StatusUpdateRequest request,
            Authentication authentication) {
        return applicationService.updateStatus(jobId, applicationId, request, authentication.getName());
    }

    @PatchMapping("/{jobId}/applications/{applicationId}/notes")
    public ApplicationDtos.ApplicationDetail updateNotes(
            @PathVariable Long jobId,
            @PathVariable Long applicationId,
            @RequestBody ApplicationDtos.NotesRequest request,
            Authentication authentication) {
        return applicationService.updateNotes(jobId, applicationId, request, authentication.getName());
    }

    @PostMapping("/{jobId}/applications/{applicationId}/interviews")
    public ApplicationDtos.ApplicationDetail scheduleInterview(
            @PathVariable Long jobId,
            @PathVariable Long applicationId,
            @RequestBody ApplicationDtos.InterviewRequest request,
            Authentication authentication) {
        return applicationService.scheduleInterview(jobId, applicationId, request, authentication.getName());
    }

    @PatchMapping("/{jobId}/applications/{applicationId}/interviews/{interviewId}")
    public ApplicationDtos.ApplicationDetail updateInterview(
            @PathVariable Long jobId,
            @PathVariable Long applicationId,
            @PathVariable Long interviewId,
            @RequestBody ApplicationDtos.InterviewUpdateRequest request,
            Authentication authentication) {
        return applicationService.updateInterview(jobId, applicationId, interviewId, request, authentication.getName());
    }

    @GetMapping("/{jobId}/applications/export")
    public ResponseEntity<String> exportApplications(@PathVariable Long jobId,
                                                     @RequestParam(required = false) String status,
                                                     Authentication authentication) {
        String csv = applicationService.exportCsv(jobId, status, authentication.getName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"applications-job-" + jobId + ".csv\"");
        return new ResponseEntity<>(csv, headers, HttpStatus.OK);
    }

    private User admin(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"));
    }
}
