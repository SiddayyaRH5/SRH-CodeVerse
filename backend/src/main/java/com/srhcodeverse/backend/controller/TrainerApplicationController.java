package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.TrainerApplicationRequest;
import com.srhcodeverse.backend.dto.TrainerApplicationResponse;
import com.srhcodeverse.backend.dto.TrainerApplicationReviewRequest;
import com.srhcodeverse.backend.service.TrainerApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public trainer-application endpoints live under /api/auth (permitAll); review
 * endpoints live under /api/admin and require an administrator role.
 */
@RestController
public class TrainerApplicationController {

    private final TrainerApplicationService service;

    public TrainerApplicationController(TrainerApplicationService service) {
        this.service = service;
    }

    @PostMapping("/api/auth/trainer-applications")
    public ResponseEntity<TrainerApplicationResponse> submit(
            @Valid @RequestBody TrainerApplicationRequest request) {
        return ResponseEntity.ok(service.submit(request));
    }

    @GetMapping("/api/auth/trainer-applications/status")
    public ResponseEntity<TrainerApplicationResponse> status(
            @RequestParam Long id, @RequestParam String email) {
        return ResponseEntity.ok(service.status(id, email));
    }

    @GetMapping("/api/admin/trainer-applications")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<List<TrainerApplicationResponse>> list(
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(service.list(status));
    }

    @PutMapping("/api/admin/trainer-applications/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<TrainerApplicationResponse> approve(
            @PathVariable Long id,
            @RequestBody(required = false) TrainerApplicationReviewRequest review,
            Authentication authentication) {
        String note = review == null ? null : review.getNote();
        return ResponseEntity.ok(service.approve(id, authentication.getName(), note));
    }

    @PutMapping("/api/admin/trainer-applications/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','SUPER_ADMIN')")
    public ResponseEntity<TrainerApplicationResponse> reject(
            @PathVariable Long id,
            @RequestBody(required = false) TrainerApplicationReviewRequest review,
            Authentication authentication) {
        String note = review == null ? null : review.getNote();
        return ResponseEntity.ok(service.reject(id, authentication.getName(), note));
    }
}
