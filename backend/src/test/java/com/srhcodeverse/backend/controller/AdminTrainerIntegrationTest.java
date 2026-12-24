package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.exception.ApiError;
import com.srhcodeverse.backend.exception.GlobalExceptionHandler;
import com.srhcodeverse.backend.security.CustomUserDetails;
import com.srhcodeverse.backend.service.TrainerPermissionService;
import com.srhcodeverse.backend.service.VideoUrlValidator;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.LockedException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit verification tests for Admin & Trainer security validators, account status enforcement,
 * and RBAC role helpers.
 * NOTE: Full SpringBootTest integration runs require JDK + Maven + MySQL/H2.
 */
class AdminTrainerIntegrationTest {

    @Test
    void videoUrlValidatorAcceptsSafeHttpsUrlsAndDetectsProviders() {
        assertEquals("YOUTUBE", VideoUrlValidator.detectProvider("https://www.youtube.com/watch?v=dQw4w9WgXcQ"));
        assertEquals("YOUTUBE", VideoUrlValidator.detectProvider("https://youtu.be/dQw4w9WgXcQ"));
        assertEquals("VIMEO", VideoUrlValidator.detectProvider("https://vimeo.com/123456789"));
        assertEquals("DIRECT", VideoUrlValidator.detectProvider("https://cdn.kodingtree.com/lessons/intro.mp4"));
        assertNull(VideoUrlValidator.validateOptionalHttpUrl("   ", "Video URL"));
    }

    @Test
    void videoUrlValidatorRejectsSpoofedProviderHosts() {
        assertEquals("DIRECT", VideoUrlValidator.detectProvider("https://evil-youtube.com/watch?v=dQw4w9WgXcQ"));
        assertEquals("DIRECT", VideoUrlValidator.detectProvider("https://notvimeo.com/123456789"));
    }

    @Test
    void videoUrlValidatorRejectsUnsafeSchemesUserinfoAndPrivateHosts() {
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("javascript:alert(1)", "Video URL"));
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("data:text/html,<script>alert(1)</script>", "Video URL"));
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("https://user:pass@cdn.kodingtree.com/video.mp4", "Video URL"));
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("http://127.0.0.1:8080/internal", "Video URL"));
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("http://127.0.0.2/internal", "Video URL"));
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("http://169.254.169.254/latest/meta-data/", "Video URL"));
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("http://localhost/secret", "Video URL"));
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("http://api.localhost/secret", "Video URL"));
        assertThrows(IllegalArgumentException.class,
                () -> VideoUrlValidator.validateOptionalHttpUrl("http://[::1]:8080/internal", "Video URL"));
    }

    @Test
    void customUserDetailsEnforcesAccountStatus() {
        Role trainerRole = new Role();
        trainerRole.setName("TRAINER");

        User active = User.builder()
                .username("trainer_active")
                .email("active@example.com")
                .passwordHash("hashed")
                .role(trainerRole)
                .accountStatus("ACTIVE")
                .build();
        CustomUserDetails activeDetails = new CustomUserDetails(active);
        assertTrue(activeDetails.isEnabled());
        assertTrue(activeDetails.isAccountNonLocked());

        User suspended = User.builder()
                .username("trainer_suspended")
                .email("suspended@example.com")
                .passwordHash("hashed")
                .role(trainerRole)
                .accountStatus("SUSPENDED")
                .build();
        CustomUserDetails suspendedDetails = new CustomUserDetails(suspended);
        assertFalse(suspendedDetails.isEnabled());
        assertFalse(suspendedDetails.isAccountNonLocked());

        User deactivated = User.builder()
                .username("trainer_deactivated")
                .email("deactivated@example.com")
                .passwordHash("hashed")
                .role(trainerRole)
                .accountStatus("DEACTIVATED")
                .build();
        CustomUserDetails deactivatedDetails = new CustomUserDetails(deactivated);
        assertFalse(deactivatedDetails.isEnabled());
        assertTrue(deactivatedDetails.isAccountNonLocked());
    }

    @Test
    void trainerPermissionServiceRecognizesOnlyAdminRoles() {
        assertTrue(TrainerPermissionService.isAdminRole(userWithRole("ADMIN")));
        assertFalse(TrainerPermissionService.isAdminRole(userWithRole("ORG_ADMIN")));
        assertFalse(TrainerPermissionService.isAdminRole(userWithRole("SUPER_ADMIN")));
        assertFalse(TrainerPermissionService.isAdminRole(userWithRole("TRAINER")));
        assertFalse(TrainerPermissionService.isAdminRole(userWithRole("STUDENT")));
    }

    @Test
    void userDefaultAccountStatusIsActive() {
        User u = userWithRole("STUDENT");
        assertEquals("ACTIVE", u.getAccountStatus());
        assertEquals(0, u.getTokenVersion());
    }

    @Test
    void globalExceptionHandlerMapsLockedAndConflictExceptionsSafely() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        ResponseEntity<ApiError> locked = handler.handleLocked(new LockedException("Account locked"));
        assertEquals(HttpStatus.UNAUTHORIZED, locked.getStatusCode());
        assertNotNull(locked.getBody());
        assertEquals("Invalid username or password", locked.getBody().getMessage());

        ResponseEntity<ApiError> optLock = handler.handleOptimisticLock(
                new OptimisticLockingFailureException("Row version mismatch"));
        assertEquals(HttpStatus.CONFLICT, optLock.getStatusCode());
        assertNotNull(optLock.getBody());

        ResponseEntity<ApiError> integrity = handler.handleDataIntegrity(
                new DataIntegrityViolationException("Duplicate entry for key 'uk_users_email'"));
        assertEquals(HttpStatus.CONFLICT, integrity.getStatusCode());
        assertNotNull(integrity.getBody());
        assertFalse(integrity.getBody().getMessage().contains("uk_users_email"));
    }

    private static User userWithRole(String roleName) {
        Role role = new Role();
        role.setName(roleName);
        return User.builder()
                .username("user_" + roleName.toLowerCase())
                .email(roleName.toLowerCase() + "@example.com")
                .passwordHash("hashed")
                .role(role)
                .build();
    }
}
