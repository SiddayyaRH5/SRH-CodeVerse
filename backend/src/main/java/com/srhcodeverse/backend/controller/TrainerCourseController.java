package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.CourseAdminRequest;
import com.srhcodeverse.backend.service.CourseManagementService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Trainer course management. Ownership is resolved server-side from the JWT
 * principal; the client never supplies an owner id. Administrators retain
 * management access to every course.
 */
@RestController
@RequestMapping("/api/trainer/courses")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class TrainerCourseController {

    private final CourseManagementService service;

    public TrainerCourseController(CourseManagementService service) {
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> list(Authentication authentication,
                                    @RequestParam(required = false) String status,
                                    @RequestParam(required = false) Integer page,
                                    @RequestParam(required = false) Integer size) {
        return service.listForActor(authentication.getName(), status, page, size);
    }

    @GetMapping("/{slug}")
    public Map<String, Object> get(@PathVariable String slug, Authentication authentication) {
        return service.getForActor(slug, authentication.getName());
    }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody CourseAdminRequest request,
                                      Authentication authentication) {
        return service.create(request, authentication.getName());
    }

    @PutMapping("/{slug}")
    public Map<String, Object> update(@PathVariable String slug,
                                      @Valid @RequestBody CourseAdminRequest request,
                                      Authentication authentication) {
        return service.update(slug, request, authentication.getName());
    }

    @PatchMapping("/{slug}/publish")
    public Map<String, Object> publish(@PathVariable String slug,
                                       @RequestParam boolean published,
                                       Authentication authentication) {
        return service.setPublished(slug, published, authentication.getName());
    }

    @PatchMapping("/{slug}/archive")
    public Map<String, Object> archive(@PathVariable String slug,
                                       @RequestParam boolean archived,
                                       Authentication authentication) {
        return service.setArchived(slug, archived, authentication.getName());
    }

    @DeleteMapping("/{slug}")
    public Map<String, Object> delete(@PathVariable String slug, Authentication authentication) {
        return service.delete(slug, authentication.getName());
    }
}
