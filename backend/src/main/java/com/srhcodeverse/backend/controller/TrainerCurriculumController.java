package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.CurriculumLessonRequest;
import com.srhcodeverse.backend.dto.CurriculumModuleRequest;
import com.srhcodeverse.backend.dto.CurriculumReorderRequest;
import com.srhcodeverse.backend.dto.CurriculumResponse;
import com.srhcodeverse.backend.service.CurriculumService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Trainer curriculum management. Ownership is enforced server-side for every
 * call; administrators retain access to all courses.
 */
@RestController
@RequestMapping("/api/trainer/courses/{slug}/curriculum")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class TrainerCurriculumController {

    private final CurriculumService service;

    public TrainerCurriculumController(CurriculumService service) {
        this.service = service;
    }

    @GetMapping
    public CurriculumResponse get(@PathVariable String slug, Authentication authentication) {
        return service.getCurriculum(slug, authentication.getName());
    }

    @PostMapping("/modules")
    public CurriculumResponse.ModuleView createModule(@PathVariable String slug,
                                                      @Valid @RequestBody CurriculumModuleRequest request,
                                                      Authentication authentication) {
        return service.createModule(slug, request, authentication.getName());
    }

    @PutMapping("/modules/{moduleId}")
    public CurriculumResponse.ModuleView updateModule(@PathVariable String slug,
                                                      @PathVariable Long moduleId,
                                                      @Valid @RequestBody CurriculumModuleRequest request,
                                                      Authentication authentication) {
        return service.updateModule(slug, moduleId, request, authentication.getName());
    }

    @DeleteMapping("/modules/{moduleId}")
    public ResponseEntity<Void> deleteModule(@PathVariable String slug,
                                             @PathVariable Long moduleId,
                                             Authentication authentication) {
        service.deleteModule(slug, moduleId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/lessons")
    public CurriculumResponse.LessonView createLesson(@PathVariable String slug,
                                                      @Valid @RequestBody CurriculumLessonRequest request,
                                                      Authentication authentication) {
        return service.createLesson(slug, request, authentication.getName());
    }

    @PutMapping("/lessons/{lessonId}")
    public CurriculumResponse.LessonView updateLesson(@PathVariable String slug,
                                                      @PathVariable Long lessonId,
                                                      @Valid @RequestBody CurriculumLessonRequest request,
                                                      Authentication authentication) {
        return service.updateLesson(slug, lessonId, request, authentication.getName());
    }

    @DeleteMapping("/lessons/{lessonId}")
    public ResponseEntity<Void> deleteLesson(@PathVariable String slug,
                                             @PathVariable Long lessonId,
                                             Authentication authentication) {
        service.deleteLesson(slug, lessonId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/lessons/{lessonId}/video")
    public CurriculumResponse.LessonView updateLessonVideo(@PathVariable String slug,
                                                           @PathVariable Long lessonId,
                                                           @RequestBody java.util.Map<String, Object> body,
                                                           Authentication authentication) {
        String videoUrl = body == null || body.get("videoUrl") == null ? null : String.valueOf(body.get("videoUrl"));
        String thumbnailUrl = body == null || body.get("videoThumbnailUrl") == null ? null : String.valueOf(body.get("videoThumbnailUrl"));
        Integer durationSeconds = null;
        if (body != null && body.get("videoDurationSeconds") != null && !String.valueOf(body.get("videoDurationSeconds")).isBlank()) {
            durationSeconds = Integer.valueOf(String.valueOf(body.get("videoDurationSeconds")).trim());
        }
        return service.updateLessonVideo(slug, lessonId, videoUrl, thumbnailUrl, durationSeconds, authentication.getName());
    }

    @PutMapping("/reorder")
    public CurriculumResponse reorder(@PathVariable String slug,
                                      @Valid @RequestBody CurriculumReorderRequest request,
                                      Authentication authentication) {
        return service.reorder(slug, request, authentication.getName());
    }
}
