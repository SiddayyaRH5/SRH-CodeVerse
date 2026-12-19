package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.AssignmentSubmissionRequest;
import com.srhcodeverse.backend.dto.AssignmentSubmissionResponse;
import com.srhcodeverse.backend.dto.StudentAssignmentResponse;
import com.srhcodeverse.backend.service.AssignmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Student assignment workspace. /api/courses/** is public at the URL level, so
 * authentication and enrollment are enforced here and in the service.
 */
@RestController
@RequestMapping("/api/courses/{slug}/assignments")
public class StudentAssignmentController {

    private final AssignmentService service;

    public StudentAssignmentController(AssignmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<StudentAssignmentResponse> list(@PathVariable String slug, Authentication authentication) {
        return service.listStudentAssignments(slug, username(authentication));
    }

    @GetMapping("/{assignmentId}")
    public StudentAssignmentResponse get(@PathVariable String slug, @PathVariable Long assignmentId,
                                         Authentication authentication) {
        return service.getStudentAssignment(slug, assignmentId, username(authentication));
    }

    @PostMapping("/{assignmentId}/submissions")
    public AssignmentSubmissionResponse submit(@PathVariable String slug, @PathVariable Long assignmentId,
                                               @Valid @RequestBody AssignmentSubmissionRequest request,
                                               Authentication authentication) {
        return service.submit(slug, assignmentId, request, username(authentication));
    }

    @GetMapping("/{assignmentId}/my-submission")
    public List<AssignmentSubmissionResponse> mySubmission(@PathVariable String slug,
                                                           @PathVariable Long assignmentId,
                                                           Authentication authentication) {
        return service.mySubmissions(slug, assignmentId, username(authentication));
    }

    private String username(Authentication authentication) {
        if (authentication == null || authentication.getName() == null
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return authentication.getName();
    }
}
