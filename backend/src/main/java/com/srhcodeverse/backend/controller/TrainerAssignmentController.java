package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.AssignmentRequest;
import com.srhcodeverse.backend.dto.AssignmentSubmissionResponse;
import com.srhcodeverse.backend.dto.GradeSubmissionRequest;
import com.srhcodeverse.backend.dto.TrainerAssignmentResponse;
import com.srhcodeverse.backend.service.AssignmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Trainer assignment management. Course ownership is enforced by the service
 * from the authenticated principal.
 */
@RestController
@RequestMapping("/api/trainer/courses/{slug}/assignments")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class TrainerAssignmentController {

    private final AssignmentService service;

    public TrainerAssignmentController(AssignmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<TrainerAssignmentResponse> list(@PathVariable String slug, Authentication authentication) {
        return service.listTrainerAssignments(slug, authentication.getName());
    }

    @PostMapping
    public TrainerAssignmentResponse create(@PathVariable String slug,
                                            @Valid @RequestBody AssignmentRequest request,
                                            Authentication authentication) {
        return service.createAssignment(slug, request, authentication.getName());
    }

    @GetMapping("/{assignmentId}")
    public TrainerAssignmentResponse get(@PathVariable String slug, @PathVariable Long assignmentId,
                                         Authentication authentication) {
        return service.getTrainerAssignment(slug, assignmentId, authentication.getName());
    }

    @PutMapping("/{assignmentId}")
    public TrainerAssignmentResponse update(@PathVariable String slug, @PathVariable Long assignmentId,
                                            @Valid @RequestBody AssignmentRequest request,
                                            Authentication authentication) {
        return service.updateAssignment(slug, assignmentId, request, authentication.getName());
    }

    @PatchMapping("/{assignmentId}/publish")
    public TrainerAssignmentResponse publish(@PathVariable String slug, @PathVariable Long assignmentId,
                                             @RequestParam boolean published, Authentication authentication) {
        return service.setPublished(slug, assignmentId, published, authentication.getName());
    }

    /** Archive (soft delete): submissions and grading history are preserved. */
    @DeleteMapping("/{assignmentId}")
    public ResponseEntity<TrainerAssignmentResponse> archive(@PathVariable String slug,
                                                             @PathVariable Long assignmentId,
                                                             Authentication authentication) {
        return ResponseEntity.ok(service.archiveAssignment(slug, assignmentId, authentication.getName()));
    }

    @GetMapping("/{assignmentId}/submissions")
    public List<AssignmentSubmissionResponse> submissions(@PathVariable String slug,
                                                          @PathVariable Long assignmentId,
                                                          Authentication authentication,
                                                          @RequestParam(required = false) String status,
                                                          @RequestParam(required = false) Boolean late,
                                                          @RequestParam(required = false) String search,
                                                          @RequestParam(required = false) String sort) {
        return service.listSubmissions(slug, assignmentId, authentication.getName(),
                status, late, search, sort);
    }

    @GetMapping("/{assignmentId}/submissions/{submissionId}")
    public AssignmentSubmissionResponse submission(@PathVariable String slug,
                                                   @PathVariable Long assignmentId,
                                                   @PathVariable Long submissionId,
                                                   Authentication authentication) {
        return service.getSubmission(slug, assignmentId, submissionId, authentication.getName());
    }

    @PostMapping("/{assignmentId}/submissions/{submissionId}/grade")
    public AssignmentSubmissionResponse grade(@PathVariable String slug,
                                              @PathVariable Long assignmentId,
                                              @PathVariable Long submissionId,
                                              @Valid @RequestBody GradeSubmissionRequest request,
                                              Authentication authentication) {
        return service.gradeSubmission(slug, assignmentId, submissionId, request,
                authentication.getName());
    }
}
