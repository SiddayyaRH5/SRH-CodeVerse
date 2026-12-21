package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.*;
import com.srhcodeverse.backend.service.AdminService;
import com.srhcodeverse.backend.service.CourseManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Administrator Console REST API. Strictly restricted to ADMIN, ORG_ADMIN and SUPER_ADMIN.
 * Trainers and students receive HTTP 403.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final CourseManagementService courseManagementService;

    public AdminController(AdminService adminService, CourseManagementService courseManagementService) {
        this.adminService = adminService;
        this.courseManagementService = courseManagementService;
    }

    // Dashboard & Analytics
    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return adminService.dashboard();
    }

    @GetMapping("/analytics")
    public Map<String, Object> analytics() {
        return adminService.analytics();
    }

    @GetMapping("/jobs/analytics")
    public Map<String, Object> jobAnalytics() {
        return adminService.jobAnalytics();
    }

    // Students
    @GetMapping("/students")
    public Map<String, Object> listStudents(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminService.listStudents(status, q, page, size);
    }

    @GetMapping("/students/{id}")
    public Map<String, Object> getStudent(@PathVariable Long id) {
        return adminService.getStudent(id);
    }

    @PostMapping("/students")
    public ResponseEntity<Map<String, Object>> createStudent(@RequestBody Map<String, Object> body,
                                                             Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createStudent(body, auth.getName()));
    }

    @PutMapping("/students/{id}")
    public Map<String, Object> updateStudent(@PathVariable Long id,
                                             @RequestBody Map<String, Object> body,
                                             Authentication auth) {
        return adminService.updateStudent(id, body, auth.getName());
    }

    @PatchMapping("/students/{id}/status")
    public Map<String, Object> updateStudentStatus(@PathVariable Long id,
                                                   @RequestBody Map<String, String> body,
                                                   Authentication auth) {
        String status = body == null ? null : body.get("status");
        return adminService.updateStudentStatus(id, status, auth.getName());
    }

    // Trainers
    @GetMapping("/trainers")
    public Map<String, Object> listTrainers(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminService.listTrainers(status, q, page, size);
    }

    @GetMapping("/trainers/{id}")
    public Map<String, Object> getTrainer(@PathVariable Long id) {
        return adminService.getTrainer(id);
    }

    @PostMapping("/trainers")
    public ResponseEntity<Map<String, Object>> createTrainer(@RequestBody Map<String, Object> body,
                                                             Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createTrainer(body, auth.getName()));
    }

    @PutMapping("/trainers/{id}")
    public Map<String, Object> updateTrainer(@PathVariable Long id,
                                             @RequestBody Map<String, Object> body,
                                             Authentication auth) {
        return adminService.updateTrainer(id, body, auth.getName());
    }

    @PatchMapping("/trainers/{id}/status")
    public Map<String, Object> updateTrainerStatus(@PathVariable Long id,
                                                   @RequestBody Map<String, String> body,
                                                   Authentication auth) {
        String status = body == null ? null : body.get("status");
        return adminService.updateTrainerStatus(id, status, auth.getName());
    }

    @GetMapping("/trainers/{id}/permissions")
    public Map<String, Object> getTrainerPermissions(@PathVariable Long id) {
        return adminService.getTrainerPermissions(id);
    }

    @PutMapping("/trainers/{id}/permissions")
    public Map<String, Object> updateTrainerPermissions(@PathVariable Long id,
                                                        @RequestBody Map<String, Object> body,
                                                        Authentication auth) {
        return adminService.updateTrainerPermissions(id, body, auth.getName());
    }

    @GetMapping("/trainers/{id}/courses")
    public List<Map<String, Object>> getTrainerCourses(@PathVariable Long id) {
        return adminService.getTrainerCourses(id);
    }

    @PostMapping("/courses/{slug}/trainers")
    public Map<String, Object> assignTrainer(@PathVariable String slug,
                                             @RequestBody Map<String, Object> body,
                                             Authentication auth) {
        Object rawId = body == null ? null : body.get("trainerId");
        if (rawId == null) {
            throw new IllegalArgumentException("trainerId is required");
        }
        Long trainerId = Long.valueOf(String.valueOf(rawId));
        return adminService.assignTrainerToCourse(slug, trainerId, auth.getName());
    }

    @DeleteMapping("/courses/{slug}/trainers/{trainerId}")
    public Map<String, Object> removeTrainer(@PathVariable String slug,
                                             @PathVariable Long trainerId,
                                             Authentication auth) {
        return adminService.removeTrainerFromCourse(slug, trainerId, auth.getName());
    }

    // Trainer Invitations
    @GetMapping("/trainer-invitations")
    public List<Map<String, Object>> listTrainerInvitations() {
        return adminService.listTrainerInvitations();
    }

    @PostMapping("/trainer-invitations")
    public ResponseEntity<Map<String, Object>> createTrainerInvitation(@RequestBody Map<String, Object> body,
                                                                       Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createTrainerInvitation(body, auth.getName()));
    }

    @PostMapping("/trainer-invitations/{id}/revoke")
    public Map<String, Object> revokeTrainerInvitation(@PathVariable Long id, Authentication auth) {
        return adminService.revokeTrainerInvitation(id, auth.getName());
    }

    // Courses Admin
    @GetMapping("/courses")
    public Map<String, Object> listCourses(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            Authentication auth) {
        return adminService.listCourses(status, page, size, auth.getName());
    }

    @PostMapping("/courses/{slug}/approve")
    public Map<String, Object> approveCourse(@PathVariable String slug,
                                             @RequestBody(required = false) Map<String, Object> body,
                                             Authentication auth) {
        String note = body == null ? null : (String) body.get("note");
        boolean publish = body == null || !Boolean.FALSE.equals(body.get("publish"));
        return adminService.approveCourse(slug, note, publish, auth.getName());
    }

    @PostMapping("/courses/{slug}/reject")
    public Map<String, Object> rejectCourse(@PathVariable String slug,
                                            @RequestBody(required = false) Map<String, Object> body,
                                            Authentication auth) {
        String note = body == null ? null : (String) body.get("note");
        return adminService.rejectCourse(slug, note, auth.getName());
    }

    @PatchMapping("/courses/{slug}/publish")
    public Map<String, Object> publishCourse(@PathVariable String slug,
                                             @RequestParam boolean published,
                                             Authentication auth) {
        return courseManagementService.setPublished(slug, published, auth.getName());
    }

    @PatchMapping("/courses/{slug}/archive")
    public Map<String, Object> archiveCourse(@PathVariable String slug,
                                             @RequestParam boolean archived,
                                             Authentication auth) {
        return courseManagementService.setArchived(slug, archived, auth.getName());
    }

    @DeleteMapping("/courses/{slug}")
    public Map<String, Object> deleteCourse(@PathVariable String slug, Authentication auth) {
        return courseManagementService.delete(slug, auth.getName());
    }

    @PatchMapping("/courses/{slug}/pricing")
    public Map<String, Object> updateCoursePricing(@PathVariable String slug,
                                                   @RequestBody Map<String, Object> body,
                                                   Authentication auth) {
        return adminService.updateCoursePricing(slug, body, auth.getName());
    }

    // Course Categories
    @GetMapping("/course-categories")
    public List<CourseCategory> listCourseCategories() {
        return adminService.listCourseCategories();
    }

    @PostMapping("/course-categories")
    public ResponseEntity<CourseCategory> createCourseCategory(@RequestBody Map<String, Object> body,
                                                               Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createCourseCategory(body, auth.getName()));
    }

    @PutMapping("/course-categories/{id}")
    public CourseCategory updateCourseCategory(@PathVariable Long id,
                                               @RequestBody Map<String, Object> body,
                                               Authentication auth) {
        return adminService.updateCourseCategory(id, body, auth.getName());
    }

    @DeleteMapping("/course-categories/{id}")
    public ResponseEntity<Void> deleteCourseCategory(@PathVariable Long id, Authentication auth) {
        adminService.deleteCourseCategory(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // Job Categories
    @GetMapping("/job-categories")
    public List<JobCategory> listJobCategories() {
        return adminService.listJobCategories();
    }

    @PostMapping("/job-categories")
    public ResponseEntity<JobCategory> createJobCategory(@RequestBody Map<String, Object> body,
                                                         Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createJobCategory(body, auth.getName()));
    }

    @PutMapping("/job-categories/{id}")
    public JobCategory updateJobCategory(@PathVariable Long id,
                                         @RequestBody Map<String, Object> body,
                                         Authentication auth) {
        return adminService.updateJobCategory(id, body, auth.getName());
    }

    @DeleteMapping("/job-categories/{id}")
    public ResponseEntity<Void> deleteJobCategory(@PathVariable Long id, Authentication auth) {
        adminService.deleteJobCategory(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // Companies
    @GetMapping("/companies")
    public List<Company> listCompanies() {
        return adminService.listCompanies();
    }

    @PostMapping("/companies")
    public ResponseEntity<Company> createCompany(@RequestBody Map<String, Object> body,
                                                 Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createCompany(body, auth.getName()));
    }

    @PutMapping("/companies/{id}")
    public Company updateCompany(@PathVariable Long id,
                                 @RequestBody Map<String, Object> body,
                                 Authentication auth) {
        return adminService.updateCompany(id, body, auth.getName());
    }

    @DeleteMapping("/companies/{id}")
    public ResponseEntity<Void> deleteCompany(@PathVariable Long id, Authentication auth) {
        adminService.deleteCompany(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // Announcements & Notifications
    @GetMapping("/announcements")
    public List<Announcement> listAnnouncements() {
        return adminService.listAnnouncements();
    }

    @PostMapping("/announcements")
    public ResponseEntity<Announcement> createAnnouncement(@RequestBody Map<String, Object> body,
                                                           Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createAnnouncement(body, auth.getName()));
    }

    @PutMapping("/announcements/{id}")
    public Announcement updateAnnouncement(@PathVariable Long id,
                                           @RequestBody Map<String, Object> body,
                                           Authentication auth) {
        return adminService.updateAnnouncement(id, body, auth.getName());
    }

    @DeleteMapping("/announcements/{id}")
    public ResponseEntity<Void> deleteAnnouncement(@PathVariable Long id, Authentication auth) {
        adminService.deleteAnnouncement(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/notifications/broadcast")
    public Map<String, Object> broadcastNotification(@RequestBody Map<String, Object> body,
                                                     Authentication auth) {
        return adminService.broadcastNotification(body, auth.getName());
    }

    // Audit Logs
    @GetMapping("/audit-logs")
    public Map<String, Object> listAuditLogs(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return adminService.listAuditLogs(action, q, page, size);
    }

    // Platform Settings
    @GetMapping("/settings")
    public List<PlatformSetting> listSettings() {
        return adminService.listSettings();
    }

    @PutMapping("/settings")
    public PlatformSetting saveSetting(@RequestBody Map<String, Object> body, Authentication auth) {
        return adminService.saveSetting(body, auth.getName());
    }
}
