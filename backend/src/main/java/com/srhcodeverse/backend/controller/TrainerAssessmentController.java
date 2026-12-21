package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.AssessmentDtos;
import com.srhcodeverse.backend.dto.AssessmentRequests;
import com.srhcodeverse.backend.service.AssessmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Trainer assessment management. Course ownership is enforced by the service
 * from the authenticated principal.
 */
@RestController
@RequestMapping("/api/trainer/courses/{slug}/assessments")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class TrainerAssessmentController {

    private final AssessmentService service;

    public TrainerAssessmentController(AssessmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<AssessmentDtos.TrainerAssessment> list(@PathVariable String slug, Authentication authentication) {
        return service.listAssessments(slug, authentication.getName());
    }

    @PostMapping
    public AssessmentDtos.TrainerAssessment create(@PathVariable String slug,
                                                   @Valid @RequestBody AssessmentRequests.AssessmentConfig request,
                                                   Authentication authentication) {
        return service.createAssessment(slug, request, authentication.getName());
    }

    @GetMapping("/{assessmentId}")
    public AssessmentDtos.TrainerAssessment get(@PathVariable String slug, @PathVariable Long assessmentId,
                                                Authentication authentication) {
        return service.getAssessment(slug, assessmentId, authentication.getName());
    }

    @PutMapping("/{assessmentId}")
    public AssessmentDtos.TrainerAssessment update(@PathVariable String slug, @PathVariable Long assessmentId,
                                                  @Valid @RequestBody AssessmentRequests.AssessmentConfig request,
                                                  Authentication authentication) {
        return service.updateAssessment(slug, assessmentId, request, authentication.getName());
    }

    @PatchMapping("/{assessmentId}/publish")
    public AssessmentDtos.TrainerAssessment publish(@PathVariable String slug, @PathVariable Long assessmentId,
                                                   @RequestParam boolean published, Authentication authentication) {
        return service.setPublished(slug, assessmentId, published, authentication.getName());
    }

    @DeleteMapping("/{assessmentId}")
    public AssessmentDtos.TrainerAssessment archive(@PathVariable String slug, @PathVariable Long assessmentId,
                                                    Authentication authentication) {
        return service.archiveAssessment(slug, assessmentId, authentication.getName());
    }

    @PatchMapping("/{assessmentId}/results/release")
    public AssessmentDtos.TrainerAssessment release(@PathVariable String slug, @PathVariable Long assessmentId,
                                                    @RequestParam boolean released, Authentication authentication) {
        return service.setResultsReleased(slug, assessmentId, released, authentication.getName());
    }

    @GetMapping("/{assessmentId}/questions")
    public List<AssessmentDtos.TrainerQuestion> questions(@PathVariable String slug,
                                                          @PathVariable Long assessmentId,
                                                          Authentication authentication) {
        return service.listQuestions(slug, assessmentId, authentication.getName());
    }

    @PostMapping("/{assessmentId}/questions")
    public AssessmentDtos.TrainerQuestion addQuestion(@PathVariable String slug, @PathVariable Long assessmentId,
                                                     @Valid @RequestBody AssessmentRequests.Question request,
                                                     Authentication authentication) {
        return service.addQuestion(slug, assessmentId, request, authentication.getName());
    }

    @PutMapping("/{assessmentId}/questions/{questionId}")
    public AssessmentDtos.TrainerQuestion updateQuestion(@PathVariable String slug, @PathVariable Long assessmentId,
                                                        @PathVariable Long questionId,
                                                        @Valid @RequestBody AssessmentRequests.Question request,
                                                        Authentication authentication) {
        return service.updateQuestion(slug, assessmentId, questionId, request, authentication.getName());
    }

    @DeleteMapping("/{assessmentId}/questions/{questionId}")
    public ResponseEntity<Void> deleteQuestion(@PathVariable String slug, @PathVariable Long assessmentId,
                                               @PathVariable Long questionId, Authentication authentication) {
        service.deleteQuestion(slug, assessmentId, questionId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{assessmentId}/questions/reorder")
    public List<AssessmentDtos.TrainerQuestion> reorder(@PathVariable String slug, @PathVariable Long assessmentId,
                                                        @Valid @RequestBody AssessmentRequests.Reorder request,
                                                        Authentication authentication) {
        return service.reorderQuestions(slug, assessmentId, request.questionIds(), authentication.getName());
    }

    @PostMapping("/{assessmentId}/questions/from-bank/{bankItemId}")
    public AssessmentDtos.TrainerQuestion fromBank(@PathVariable String slug, @PathVariable Long assessmentId,
                                                   @PathVariable Long bankItemId, Authentication authentication) {
        return service.addQuestionFromBank(slug, assessmentId, bankItemId, authentication.getName());
    }

    @GetMapping("/{assessmentId}/results")
    public Map<String, Object> results(@PathVariable String slug, @PathVariable Long assessmentId,
                                       Authentication authentication) {
        return service.getResults(slug, assessmentId, authentication.getName());
    }

    @GetMapping("/{assessmentId}/attempts")
    public List<AssessmentDtos.AttemptResult> attempts(@PathVariable String slug,
                                                       @PathVariable Long assessmentId,
                                                       Authentication authentication) {
        return service.listAttemptsForGrading(slug, assessmentId, authentication.getName());
    }

    @PostMapping("/{assessmentId}/attempts/{attemptId}/answers/{questionId}/grade")
    public AssessmentDtos.AttemptResult grade(@PathVariable String slug, @PathVariable Long assessmentId,
                                              @PathVariable Long attemptId, @PathVariable Long questionId,
                                              @Valid @RequestBody AssessmentRequests.Grade request,
                                              Authentication authentication) {
        return service.gradeAnswer(slug, assessmentId, attemptId, questionId, request,
                authentication.getName());
    }
}
