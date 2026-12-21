package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.service.AdminService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Public endpoints for validating and accepting administrator-issued trainer invitations.
 * Security is enforced inside {@link AdminService} via SHA-256 hash lookup,
 * constant-time comparison, expiry checks, and single-use status transitions.
 */
@RestController
@RequestMapping("/api/auth/trainer-invitations")
public class TrainerInvitationAuthController {

    private final AdminService adminService;

    public TrainerInvitationAuthController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/validate")
    public ResponseEntity<Map<String, Object>> validate(@RequestParam("token") String token) {
        return ResponseEntity.ok(adminService.validateTrainerInvitation(token));
    }

    @PostMapping("/accept")
    public ResponseEntity<Map<String, Object>> accept(@RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.acceptTrainerInvitation(body));
    }
}
