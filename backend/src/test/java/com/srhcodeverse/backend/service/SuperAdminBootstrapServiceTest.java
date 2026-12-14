package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.repository.OAuthIdentityRepository;
import com.srhcodeverse.backend.repository.OtpChallengeRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.SecurityAuditEventRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class SuperAdminBootstrapServiceTest {

    private SuperAdminBootstrapService service(boolean enabled, String secret, String targetEmail) {
        SuperAdminBootstrapService svc = new SuperAdminBootstrapService(
                mock(UserRepository.class), mock(RoleRepository.class),
                mock(OtpChallengeRepository.class), mock(OAuthIdentityRepository.class),
                mock(SecurityAuditEventRepository.class));
        ReflectionTestUtils.setField(svc, "enabled", enabled);
        ReflectionTestUtils.setField(svc, "configuredSecret", secret);
        ReflectionTestUtils.setField(svc, "configuredTargetEmail", targetEmail);
        return svc;
    }

    @Test
    void disabledByDefaultFailsSafely() {
        SuperAdminBootstrapService svc = service(false, "test-bootstrap-secret-123456", "owner@example.test");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> svc.bootstrap("test-bootstrap-secret-123456"));
        assertEquals("Super-admin bootstrap is disabled", ex.getMessage());
    }

    @Test
    void missingTargetEmailFailsWhenEnabled() {
        SuperAdminBootstrapService svc = service(true, "test-bootstrap-secret-123456", " ");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> svc.bootstrap("test-bootstrap-secret-123456"));
        assertEquals("Super-admin bootstrap target email is not configured", ex.getMessage());
    }

    @Test
    void invalidTargetEmailFailsWhenEnabled() {
        SuperAdminBootstrapService svc = service(true, "test-bootstrap-secret-123456", "not-an-email");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> svc.bootstrap("test-bootstrap-secret-123456"));
        assertEquals("Super-admin bootstrap target email is invalid", ex.getMessage());
    }

    @Test
    void missingOrShortSecretIsRejectedWhenEnabled() {
        SuperAdminBootstrapService svc = service(true, "short", "owner@example.test");
        assertThrows(IllegalArgumentException.class, () -> svc.bootstrap("short"));
        SuperAdminBootstrapService missing = service(true, "", "owner@example.test");
        assertThrows(IllegalArgumentException.class, () -> missing.bootstrap(""));
    }

    @Test
    void wrongSecretIsRejectedConstantTimePath() {
        SuperAdminBootstrapService svc = service(true, "test-bootstrap-secret-123456", "owner@example.test");
        assertThrows(IllegalArgumentException.class, () -> svc.bootstrap("wrong-bootstrap-secret-123456"));
    }
}
