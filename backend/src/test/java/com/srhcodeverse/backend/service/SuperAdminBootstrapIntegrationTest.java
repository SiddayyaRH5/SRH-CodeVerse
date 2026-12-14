package com.srhcodeverse.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.OAuthIdentity;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.OAuthIdentityRepository;
import com.srhcodeverse.backend.repository.OtpChallengeRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.SecurityAuditEventRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:superadminbootstrap;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=super-admin-bootstrap-test-secret-key-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=super-admin-bootstrap-hmac-secret-32b",
        "bootstrap.super-admin.enabled=true",
        "bootstrap.super-admin.target-email=owner-bootstrap@example.test",
        "bootstrap.super-admin.secret=test-bootstrap-secret-123456"
})
class SuperAdminBootstrapIntegrationTest {

    private static final String SECRET = "test-bootstrap-secret-123456";
    private static final String PASSWORD = "SecretPass1";
    private static final String TARGET_EMAIL = "owner-bootstrap@example.test";

    @Autowired private SuperAdminBootstrapService service;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private OAuthIdentityRepository oauthRepository;
    @Autowired private OtpChallengeRepository otpRepository;
    @Autowired private SecurityAuditEventRepository auditRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private MockMvc mockMvc;

    private User target;

    @BeforeEach
    void setUp() {
        auditRepository.deleteAll();
        oauthRepository.deleteAll();
        otpRepository.deleteAll();
        userRepository.deleteAll();
        for (String role : new String[]{"STUDENT", "TRAINER", "SUPER_ADMIN"}) {
            if (roleRepository.findByName(role).isEmpty()) {
                roleRepository.save(Role.builder().name(role).build());
            }
        }
        target = userRepository.save(User.builder()
                .username("owner_" + UUID.randomUUID().toString().substring(0, 8))
                .email(TARGET_EMAIL)
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .role(roleRepository.findByName("STUDENT").orElseThrow())
                .build());
        oauthRepository.save(OAuthIdentity.builder()
                .provider("google").providerUserId("sub-" + UUID.randomUUID()).user(target).build());
    }

    @Test
    void promotesTheExistingVerifiedAccount() {
        String hashBefore = target.getPasswordHash();
        var result = service.bootstrap(SECRET);

        User promoted = userRepository.findById(target.getId()).orElseThrow();
        assertEquals("SUPER_ADMIN", promoted.getRole().getName());
        assertEquals(hashBefore, promoted.getPasswordHash());
        assertTrue(passwordEncoder.matches(PASSWORD, promoted.getPasswordHash()));
        assertEquals(TARGET_EMAIL, promoted.getEmail());
        assertEquals(target.getUsername(), promoted.getUsername());
        assertEquals("SUPER_ADMIN", result.get("role"));
        assertEquals(1, auditRepository.findByActionOrderByCreatedAtDesc("SUPER_ADMIN_BOOTSTRAP_COMPLETED").size());
    }

    @Test
    void rejectsAMissingAccount() {
        oauthRepository.deleteAll();
        userRepository.deleteAll();
        assertThrows(IllegalArgumentException.class, () -> service.bootstrap(SECRET));
    }

    @Test
    void rejectsAnUnverifiedEmail() {
        oauthRepository.deleteAll();
        assertThrows(IllegalStateException.class, () -> service.bootstrap(SECRET));
        assertEquals("STUDENT", userRepository.findById(target.getId()).orElseThrow().getRole().getName());
    }

    @Test
    void rejectsAnIncorrectSecret() {
        assertThrows(IllegalArgumentException.class, () -> service.bootstrap("wrong-secret-123456"));
        assertThrows(IllegalArgumentException.class, () -> service.bootstrap(null));
        assertThrows(IllegalArgumentException.class, () -> service.bootstrap("short"));
        assertEquals("STUDENT", userRepository.findById(target.getId()).orElseThrow().getRole().getName());
        assertEquals(0, auditRepository.count());
    }

    @Test
    void refusesWhenASuperAdminAlreadyExists() {
        userRepository.save(User.builder()
                .username("existing_super")
                .email("existing-super@example.test")
                .passwordHash("encoded")
                .role(roleRepository.findByName("SUPER_ADMIN").orElseThrow())
                .build());
        assertThrows(IllegalStateException.class, () -> service.bootstrap(SECRET));
        assertEquals("STUDENT", userRepository.findById(target.getId()).orElseThrow().getRole().getName());
    }

    @Test
    void repeatedExecutionIsRejected() {
        service.bootstrap(SECRET);
        assertThrows(IllegalStateException.class, () -> service.bootstrap(SECRET));
        assertEquals(1, auditRepository.count());
    }

    @Test
    void promotedSuperAdminReceivesTheRoleInANewJwtAndCanUseAdminApis() throws Exception {
        service.bootstrap(SECRET);

        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + TARGET_EMAIL
                                + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("SUPER_ADMIN"))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(body).get("token").asText();
        assertEquals("SUPER_ADMIN", jwtUtil.extractRole(token));

        mockMvc.perform(get("/api/admin/jobs/ingestion/status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void studentAndTrainerCannotAccessAdminFunctions() throws Exception {
        String student = userWithRole("STUDENT");
        String trainer = userWithRole("TRAINER");

        mockMvc.perform(get("/api/admin/jobs/ingestion/status")
                        .header("Authorization", "Bearer " + jwtUtil.generateToken(student, "STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/jobs/ingestion/status")
                        .header("Authorization", "Bearer " + jwtUtil.generateToken(trainer, "TRAINER")))
                .andExpect(status().isForbidden());
    }

    private String userWithRole(String roleName) {
        String username = roleName.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder()
                .username(username).email(username + "@example.test")
                .passwordHash("encoded").role(roleRepository.findByName(roleName).orElseThrow())
                .build());
        return username;
    }
}
