package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.SecurityAuditEvent;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.OAuthIdentityRepository;
import com.srhcodeverse.backend.repository.OtpChallengeRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.SecurityAuditEventRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One-time promotion of the verified platform owner account to the first SUPER_ADMIN.
 *
 * Safety rules:
 * - Disabled unless explicitly enabled in the environment.
 * - Requires a dedicated, sufficiently long bootstrap secret (constant-time compare).
 * - Only the exact target email can be promoted.
 * - Refuses when any SUPER_ADMIN already exists (idempotent, no re-promotion).
 * - Requires evidence that the email was verified (consumed registration OTP or an OAuth identity).
 * - Only changes the role: password, username, profile and all other fields are preserved.
 * - Writes a security audit event and never logs the secret.
 */
@Service
public class SuperAdminBootstrapService {

    private static final String REGISTRATION_PURPOSE = "REGISTRATION";
    private static final int MIN_SECRET_LENGTH = 16;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final OtpChallengeRepository otpChallengeRepository;
    private final OAuthIdentityRepository oauthIdentityRepository;
    private final SecurityAuditEventRepository auditRepository;

    @Value("${bootstrap.super-admin.enabled:false}")
    private boolean enabled;

    @Value("${bootstrap.super-admin.secret:}")
    private String configuredSecret;

    @Value("${bootstrap.super-admin.target-email:}")
    private String configuredTargetEmail;

    public SuperAdminBootstrapService(UserRepository userRepository, RoleRepository roleRepository,
                                      OtpChallengeRepository otpChallengeRepository,
                                      OAuthIdentityRepository oauthIdentityRepository,
                                      SecurityAuditEventRepository auditRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.otpChallengeRepository = otpChallengeRepository;
        this.oauthIdentityRepository = oauthIdentityRepository;
        this.auditRepository = auditRepository;
    }

    @Transactional
    public Map<String, Object> bootstrap(String providedSecret) {
        if (!enabled) {
            throw new IllegalStateException("Super-admin bootstrap is disabled");
        }
        String targetEmail = normalizeTargetEmail();
        if (!secretMatches(providedSecret)) {
            throw new IllegalArgumentException("Invalid bootstrap authorization");
        }

        Role superAdminRole = roleRepository.findByName("SUPER_ADMIN")
                .orElseThrow(() -> new IllegalStateException("SUPER_ADMIN role is not seeded"));
        User candidate = userRepository.findByEmailIgnoreCase(targetEmail)
                .orElseThrow(() -> new IllegalArgumentException("No account exists for the bootstrap email"));

        // Serialize concurrent bootstrap attempts on the candidate row.
        User user = userRepository.findByUsernameForUpdate(candidate.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("No account exists for the bootstrap email"));

        if (userRepository.existsByRole(superAdminRole)) {
            throw new IllegalStateException("A SUPER_ADMIN already exists; bootstrap is disabled");
        }
        if (!isEmailVerified(user)) {
            throw new IllegalStateException("The account email has not been verified");
        }

        String previousRole = user.getRole() == null ? "none" : user.getRole().getName();
        user.setRole(superAdminRole);
        userRepository.save(user);

        auditRepository.save(SecurityAuditEvent.builder()
                .action("SUPER_ADMIN_BOOTSTRAP_COMPLETED")
                .actor("system:bootstrap")
                .target(user.getEmail())
                .details("Promoted username " + user.getUsername() + " from " + previousRole
                        + " to SUPER_ADMIN via the one-time bootstrap.")
                .build());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("email", user.getEmail());
        result.put("username", user.getUsername());
        result.put("previousRole", previousRole);
        result.put("role", superAdminRole.getName());
        return result;
    }

    private boolean isEmailVerified(User user) {
        if (user.getEmail() == null) return false;
        return otpChallengeRepository.existsByEmailAndPurposeAndConsumedAtIsNotNull(
                user.getEmail(), REGISTRATION_PURPOSE)
                || oauthIdentityRepository.existsByUser(user);
    }

    private boolean secretMatches(String provided) {
        if (provided == null || configuredSecret == null
                || configuredSecret.length() < MIN_SECRET_LENGTH) {
            return false;
        }
        return MessageDigest.isEqual(provided.getBytes(StandardCharsets.UTF_8),
                configuredSecret.getBytes(StandardCharsets.UTF_8));
    }

    private String normalizeTargetEmail() {
        if (configuredTargetEmail == null || configuredTargetEmail.isBlank()) {
            throw new IllegalStateException("Super-admin bootstrap target email is not configured");
        }
        String normalized = configuredTargetEmail.trim().toLowerCase(java.util.Locale.ROOT);
        if (!normalized.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalStateException("Super-admin bootstrap target email is invalid");
        }
        return normalized;
    }

    /** Exposed for tests and controlled configuration checks only; never logged. */
    String configuredTargetEmailForTest() {
        return normalizeTargetEmail();
    }
}
