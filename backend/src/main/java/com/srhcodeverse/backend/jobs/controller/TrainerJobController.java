package com.srhcodeverse.backend.jobs.controller;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.dto.JobDtos;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.service.JobPostingService;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.service.AuditLogService;
import com.srhcodeverse.backend.service.TrainerPermissionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Map;

/**
 * Trainer-facing job management endpoints, strictly gated by the
 * {@code canManageJobs} permission granted by an administrator.
 */
@RestController
@RequestMapping("/api/trainer/jobs")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class TrainerJobController {

    private final JobPostingService jobPostingService;
    private final TrainerPermissionService permissionService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public TrainerJobController(JobPostingService jobPostingService,
                                TrainerPermissionService permissionService,
                                UserRepository userRepository,
                                AuditLogService auditLogService) {
        this.jobPostingService = jobPostingService;
        this.permissionService = permissionService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @GetMapping
    public JobDtos.PageResponse<JobDtos.JobSummary> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        requireJobPermission(authentication);
        return jobPostingService.adminList(status, page, size);
    }

    @GetMapping("/{jobId}")
    public JobDtos.JobDetail get(@PathVariable Long jobId, Authentication authentication) {
        requireJobPermission(authentication);
        return jobPostingService.getForAdmin(jobId);
    }

    @PostMapping
    public ResponseEntity<JobDtos.JobDetail> create(@Valid @RequestBody JobDtos.JobRequest request,
                                                    Authentication authentication) {
        User actor = requireJobPermission(authentication);
        JobDtos.JobDetail created = jobPostingService.create(request, actor);
        auditLogService.record("TRAINER_JOB_CREATED", actor.getUsername(),
                String.valueOf(created.id()), created.title());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{jobId}")
    public JobDtos.JobDetail update(@PathVariable Long jobId,
                                    @Valid @RequestBody JobDtos.JobRequest request,
                                    Authentication authentication) {
        User actor = requireJobPermission(authentication);
        JobDtos.JobDetail updated = jobPostingService.update(jobId, request);
        auditLogService.record("TRAINER_JOB_UPDATED", actor.getUsername(),
                String.valueOf(jobId), updated.title());
        return updated;
    }

    @PatchMapping("/{jobId}/status")
    public JobDtos.JobDetail updateStatus(@PathVariable Long jobId,
                                          @RequestBody Map<String, String> body,
                                          Authentication authentication) {
        User actor = requireJobPermission(authentication);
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
        JobDtos.JobDetail updated = jobPostingService.updateStatus(jobId, status);
        auditLogService.record("TRAINER_JOB_STATUS_UPDATED", actor.getUsername(),
                String.valueOf(jobId), "status=" + status.name());
        return updated;
    }

    private User requireJobPermission(Authentication authentication) {
        User actor = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"));
        if (!permissionService.effectivePermissions(actor).isCanManageJobs()) {
            throw new AccessDeniedException("You do not have permission to manage job postings");
        }
        return actor;
    }
}
