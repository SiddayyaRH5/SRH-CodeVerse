package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.EnrollStudentRequest;
import com.srhcodeverse.backend.dto.TrainerCourseStudentsResponse;
import com.srhcodeverse.backend.dto.TrainerStudentProgressResponse;
import com.srhcodeverse.backend.service.TrainerCourseStudentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

/**
 * Course-scoped student management for trainers. Ownership is enforced in the
 * service from the authenticated principal; administrators retain access.
 */
@RestController
@RequestMapping("/api/trainer/courses/{slug}/students")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class TrainerCourseStudentController {

    private final TrainerCourseStudentService service;

    public TrainerCourseStudentController(TrainerCourseStudentService service) {
        this.service = service;
    }

    @GetMapping
    public TrainerCourseStudentsResponse list(@PathVariable String slug,
                                              Authentication authentication,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "10") int size,
                                              @RequestParam(required = false) String search,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(required = false) String sort) {
        return service.listStudents(slug, authentication.getName(), page, size, search, status, sort);
    }

    @GetMapping("/{studentId}/progress")
    public TrainerStudentProgressResponse progress(@PathVariable String slug,
                                                   @PathVariable Long studentId,
                                                   Authentication authentication) {
        return service.getStudentProgress(slug, studentId, authentication.getName());
    }

    @PostMapping
    public TrainerCourseStudentsResponse.StudentRow enroll(@PathVariable String slug,
                                                           @Valid @RequestBody EnrollStudentRequest request,
                                                           Authentication authentication) {
        return service.enrollStudent(slug, request, authentication.getName());
    }

    @DeleteMapping("/{studentId}")
    public ResponseEntity<Void> remove(@PathVariable String slug,
                                       @PathVariable Long studentId,
                                       Authentication authentication) {
        service.removeStudent(slug, studentId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@PathVariable String slug, Authentication authentication) {
        String csv = service.exportCsv(slug, authentication.getName());
        String safeSlug = slug.replaceAll("[^A-Za-z0-9_-]", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"course-" + safeSlug + "-students.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
