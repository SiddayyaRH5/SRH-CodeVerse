package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.AssessmentDtos;
import com.srhcodeverse.backend.dto.AssessmentRequests;
import com.srhcodeverse.backend.service.AssessmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Student assessment workspace. /api/courses/** is public at the URL level, so
 * authentication and enrollment are enforced here and in the service.
 */
@RestController
@RequestMapping("/api/courses/{slug}/assessments")
public class StudentAssessmentController {

    private final AssessmentService service;

    public StudentAssessmentController(AssessmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<AssessmentDtos.StudentAssessment> list(@PathVariable String slug, Authentication authentication) {
        return service.listStudentAssessments(slug, username(authentication));
    }

    @GetMapping("/{assessmentId}")
    public AssessmentDtos.StudentAssessment get(@PathVariable String slug, @PathVariable Long assessmentId,
                                                Authentication authentication) {
        return service.getStudentAssessment(slug, assessmentId, username(authentication));
    }

    @PostMapping("/{assessmentId}/attempts")
    public AssessmentDtos.Attempt start(@PathVariable String slug, @PathVariable Long assessmentId,
                                        Authentication authentication) {
        return service.startAttempt(slug, assessmentId, username(authentication));
    }

    @GetMapping("/{assessmentId}/attempts/{attemptId}")
    public AssessmentDtos.Attempt attempt(@PathVariable String slug, @PathVariable Long assessmentId,
                                          @PathVariable Long attemptId, Authentication authentication) {
        return service.getAttempt(slug, assessmentId, attemptId, username(authentication));
    }

    @PutMapping("/{assessmentId}/attempts/{attemptId}/answers")
    public AssessmentDtos.SavedAnswer saveAnswer(@PathVariable String slug, @PathVariable Long assessmentId,
                                                 @PathVariable Long attemptId,
                                                 @Valid @RequestBody AssessmentRequests.Answer request,
                                                 Authentication authentication) {
        return service.saveAnswer(slug, assessmentId, attemptId, request, username(authentication));
    }

    @PostMapping("/{assessmentId}/attempts/{attemptId}/submit")
    public AssessmentDtos.AttemptResult submit(@PathVariable String slug, @PathVariable Long assessmentId,
                                               @PathVariable Long attemptId, Authentication authentication) {
        return service.submitAttempt(slug, assessmentId, attemptId, username(authentication));
    }

    @GetMapping("/{assessmentId}/results")
    public List<AssessmentDtos.AttemptResult> results(@PathVariable String slug, @PathVariable Long assessmentId,
                                                      Authentication authentication) {
        return service.getStudentResults(slug, assessmentId, username(authentication));
    }

    private String username(Authentication authentication) {
        if (authentication == null || authentication.getName() == null
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return authentication.getName();
    }
}
