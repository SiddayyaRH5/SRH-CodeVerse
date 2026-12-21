package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.service.TrainerCourseContentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trainer/courses/{slug}")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class TrainerCourseContentController {

    private final TrainerCourseContentService service;

    public TrainerCourseContentController(TrainerCourseContentService service) {
        this.service = service;
    }

    @GetMapping("/preview")
    public Map<String, Object> preview(@PathVariable String slug, Authentication auth) {
        return service.preview(slug, auth.getName());
    }

    // ---------- Problems ----------
    @GetMapping("/problems")
    public List<Map<String, Object>> listProblems(@PathVariable String slug, Authentication auth) {
        return service.listProblems(slug, auth.getName());
    }

    @PostMapping("/problems")
    public Map<String, Object> createProblem(@PathVariable String slug,
                                             @RequestBody Map<String, Object> body,
                                             Authentication auth) {
        return service.createProblem(slug, body, auth.getName());
    }

    @PutMapping("/problems/{problemId}")
    public Map<String, Object> updateProblem(@PathVariable String slug,
                                             @PathVariable Long problemId,
                                             @RequestBody Map<String, Object> body,
                                             Authentication auth) {
        return service.updateProblem(slug, problemId, body, auth.getName());
    }

    @DeleteMapping("/problems/{problemId}")
    public ResponseEntity<Void> deleteProblem(@PathVariable String slug,
                                              @PathVariable Long problemId,
                                              Authentication auth) {
        service.deleteProblem(slug, problemId, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // ---------- Projects ----------
    @GetMapping("/projects")
    public List<Map<String, Object>> listProjects(@PathVariable String slug, Authentication auth) {
        return service.listProjects(slug, auth.getName());
    }

    @PostMapping("/projects")
    public Map<String, Object> createProject(@PathVariable String slug,
                                             @RequestBody Map<String, Object> body,
                                             Authentication auth) {
        return service.createProject(slug, body, auth.getName());
    }

    @PutMapping("/projects/{projectId}")
    public Map<String, Object> updateProject(@PathVariable String slug,
                                             @PathVariable Long projectId,
                                             @RequestBody Map<String, Object> body,
                                             Authentication auth) {
        return service.updateProject(slug, projectId, body, auth.getName());
    }

    @DeleteMapping("/projects/{projectId}")
    public ResponseEntity<Void> deleteProject(@PathVariable String slug,
                                              @PathVariable Long projectId,
                                              Authentication auth) {
        service.deleteProject(slug, projectId, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // ---------- Resources ----------
    @GetMapping("/resources")
    public List<Map<String, Object>> listResources(@PathVariable String slug, Authentication auth) {
        return service.listResources(slug, auth.getName());
    }

    @PostMapping("/resources")
    public Map<String, Object> createResource(@PathVariable String slug,
                                              @RequestBody Map<String, Object> body,
                                              Authentication auth) {
        return service.createResource(slug, body, auth.getName());
    }

    @PutMapping("/resources/{resourceId}")
    public Map<String, Object> updateResource(@PathVariable String slug,
                                              @PathVariable Long resourceId,
                                              @RequestBody Map<String, Object> body,
                                              Authentication auth) {
        return service.updateResource(slug, resourceId, body, auth.getName());
    }

    @DeleteMapping("/resources/{resourceId}")
    public ResponseEntity<Void> deleteResource(@PathVariable String slug,
                                               @PathVariable Long resourceId,
                                               Authentication auth) {
        service.deleteResource(slug, resourceId, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // ---------- Course Announcements ----------
    @GetMapping("/announcements")
    public List<Map<String, Object>> listAnnouncements(@PathVariable String slug, Authentication auth) {
        return service.listAnnouncements(slug, auth.getName());
    }

    @PostMapping("/announcements")
    public Map<String, Object> createAnnouncement(@PathVariable String slug,
                                                  @RequestBody Map<String, Object> body,
                                                  Authentication auth) {
        return service.createAnnouncement(slug, body, auth.getName());
    }

    @PutMapping("/announcements/{announcementId}")
    public Map<String, Object> updateAnnouncement(@PathVariable String slug,
                                                  @PathVariable Long announcementId,
                                                  @RequestBody Map<String, Object> body,
                                                  Authentication auth) {
        return service.updateAnnouncement(slug, announcementId, body, auth.getName());
    }

    @DeleteMapping("/announcements/{announcementId}")
    public ResponseEntity<Void> deleteAnnouncement(@PathVariable String slug,
                                                   @PathVariable Long announcementId,
                                                   Authentication auth) {
        service.deleteAnnouncement(slug, announcementId, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // ---------- Cohorts ----------
    @GetMapping("/cohorts")
    public List<Map<String, Object>> listCohorts(@PathVariable String slug, Authentication auth) {
        return service.listCohorts(slug, auth.getName());
    }

    @PostMapping("/cohorts")
    public Map<String, Object> createCohort(@PathVariable String slug,
                                            @RequestBody Map<String, Object> body,
                                            Authentication auth) {
        return service.createCohort(slug, body, auth.getName());
    }

    @PutMapping("/cohorts/{cohortId}")
    public Map<String, Object> updateCohort(@PathVariable String slug,
                                            @PathVariable Long cohortId,
                                            @RequestBody Map<String, Object> body,
                                            Authentication auth) {
        return service.updateCohort(slug, cohortId, body, auth.getName());
    }

    @PostMapping("/cohorts/{cohortId}/students")
    public Map<String, Object> addCohortStudent(@PathVariable String slug,
                                                @PathVariable Long cohortId,
                                                @RequestBody Map<String, String> body,
                                                Authentication auth) {
        String identifier = null;
        if (body != null) {
            identifier = body.get("username");
            if (identifier == null || identifier.isBlank()) {
                identifier = body.get("email");
            }
            if (identifier == null || identifier.isBlank()) {
                identifier = body.get("identifier");
            }
        }
        return service.enrollStudentInCohort(slug, cohortId, identifier, auth.getName());
    }

    @DeleteMapping("/cohorts/{cohortId}/students/{studentId}")
    public ResponseEntity<Void> removeCohortStudent(@PathVariable String slug,
                                                    @PathVariable Long cohortId,
                                                    @PathVariable Long studentId,
                                                    Authentication auth) {
        service.removeStudentFromCohort(slug, cohortId, studentId, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/cohorts/{cohortId}")
    public ResponseEntity<Void> archiveCohort(@PathVariable String slug,
                                              @PathVariable Long cohortId,
                                              Authentication auth) {
        service.deleteCohort(slug, cohortId, auth.getName());
        return ResponseEntity.noContent().build();
    }
}
