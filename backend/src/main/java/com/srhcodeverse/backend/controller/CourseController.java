package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.*;
import com.srhcodeverse.backend.service.CourseContentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/courses")
public class CourseController {
    private static final int MAX_PAGE_SIZE = 50;
    private final CourseContentService service;

    public CourseController(CourseContentService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<CourseSummaryResponse>> courses(Authentication auth) {
        return ResponseEntity.ok(service.listCourses(auth == null ? null : auth.getName()));
    }

    @GetMapping("/paged")
    public ResponseEntity<Map<String, Object>> coursesPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication auth) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        List<CourseSummaryResponse> all = service.listCourses(auth == null ? null : auth.getName());
        int total = all.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) safeSize);
        int from = Math.min(safePage * safeSize, total);
        int to = Math.min(from + safeSize, total);
        return ResponseEntity.ok(Map.of(
                "items", all.subList(from, to),
                "page", safePage,
                "size", safeSize,
                "total", total,
                "totalPages", totalPages));
    }

    @GetMapping("/{slug}")
    public ResponseEntity<CourseDetailResponse> course(@PathVariable String slug, Authentication auth) {
        return ResponseEntity.ok(service.getCourse(slug, auth == null ? null : auth.getName()));
    }

    @GetMapping("/{slug}/lessons")
    public ResponseEntity<List<CourseLessonResponse>> lessons(@PathVariable String slug, Authentication auth) {
        return ResponseEntity.ok(service.getCourse(slug, auth == null ? null : auth.getName()).getLessons());
    }

    @GetMapping("/{slug}/problems")
    public ResponseEntity<List<CourseProblemResponse>> problems(@PathVariable String slug, Authentication auth) {
        return ResponseEntity.ok(service.problems(slug, auth == null ? null : auth.getName()));
    }

    @GetMapping("/{slug}/resources")
    public ResponseEntity<List<CourseResourceResponse>> resources(@PathVariable String slug) {
        return ResponseEntity.ok(service.resources(slug));
    }

    @GetMapping("/{slug}/projects")
    public ResponseEntity<List<CourseProjectResponse>> projects(@PathVariable String slug) {
        return ResponseEntity.ok(service.projects(slug));
    }

    @PostMapping("/{slug}/enroll")
    public ResponseEntity<CourseDetailResponse> enroll(@PathVariable String slug, Authentication auth) {
        return ResponseEntity.ok(service.enroll(slug, auth.getName()));
    }

    @PostMapping("/{slug}/progress")
    public ResponseEntity<CourseDetailResponse> progress(@PathVariable String slug,
            @RequestBody CourseProgressRequest request, Authentication auth) {
        return ResponseEntity.ok(service.updateProgress(slug, auth.getName(), request));
    }

    @GetMapping("/{slug}/problems/{problemId}")
    public ResponseEntity<CourseProblemResponse> getCourseProblem(
            @PathVariable String slug,
            @PathVariable Long problemId,
            Authentication auth) {
        return ResponseEntity.ok(
                service.getCourseProblem(slug, problemId, auth == null ? null : auth.getName()));
    }

}
