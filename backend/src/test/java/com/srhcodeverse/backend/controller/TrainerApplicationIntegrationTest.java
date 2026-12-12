package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.TrainerApplicationRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:trainerapplications;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=trainer-application-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=trainer-application-hmac-secret-at-least-32-bytes"
})
class TrainerApplicationIntegrationTest {

    private static final String APPLY = "/api/auth/trainer-applications";
    private static final String REVIEW = "/api/admin/trainer-applications";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private TrainerApplicationRepository applicationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;

    private String unique;

    @BeforeEach
    void setUp() {
        unique = UUID.randomUUID().toString().substring(0, 8);
        for (String role : new String[]{"STUDENT", "TRAINER", "ADMIN"}) {
            if (roleRepository.findByName(role).isEmpty()) {
                roleRepository.save(Role.builder().name(role).build());
            }
        }
        applicationRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String username() { return "apply" + unique; }
    private String email() { return "apply-" + unique + "@example.test"; }

    private String applicationJson(String username, String email, String password, String confirm) {
        return "{\"fullName\":\"Applicant " + unique + "\",\"username\":\"" + username
                + "\",\"email\":\"" + email + "\",\"password\":\"" + password
                + "\",\"confirmPassword\":\"" + confirm + "\",\"professionalHeadline\":\"Java trainer\""
                + ",\"biography\":\"Ten years teaching Java.\",\"areasOfExpertise\":\"Java, Spring\""
                + ",\"teachingExperience\":\"10 years\",\"qualifications\":\"M.Tech\""
                + ",\"linkedinUrl\":\"https://linkedin.com/in/applicant\",\"githubUrl\":\"https://github.com/applicant\"}";
    }

    private String defaultApplicationJson() {
        return applicationJson(username(), email(), "StrongPass1", "StrongPass1");
    }

    private long submitApplication() throws Exception {
        String body = mockMvc.perform(post(APPLY).contentType(MediaType.APPLICATION_JSON)
                        .content(defaultApplicationJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String id = body.replaceAll(".*\"id\":(\\d+).*", "$1");
        return Long.parseLong(id);
    }

    private String tokenFor(String username, String roleName) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        if (userRepository.findByUsername(username).isEmpty()) {
            userRepository.save(User.builder()
                    .username(username)
                    .email(username + "@example.test")
                    .passwordHash(passwordEncoder.encode("SecretPass1"))
                    .role(role)
                    .build());
        }
        return jwtUtil.generateToken(username, roleName);
    }

    private String auth(String token) { return "Bearer " + token; }

    @Test
    void submissionCreatesPendingApplicationWithoutAccountOrTrainerAccess() throws Exception {
        submitApplication();

        assertTrue(userRepository.findByUsername(username()).isEmpty(),
                "Submitting an application must not create an account");

        // No account exists yet, so the applicant cannot log in or reach the trainer dashboard.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + username() + "\",\"password\":\"StrongPass1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void pendingApplicantCannotAccessTrainerDashboardEvenWithAStudentToken() throws Exception {
        submitApplication();
        String studentToken = tokenFor("student" + unique, "STUDENT");
        mockMvc.perform(get("/api/trainer/dashboard").header("Authorization", auth(studentToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicatePendingApplicationIsRejected() throws Exception {
        submitApplication();
        mockMvc.perform(post(APPLY).contentType(MediaType.APPLICATION_JSON)
                        .content(defaultApplicationJson()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passwordMismatchIsRejected() throws Exception {
        mockMvc.perform(post(APPLY).contentType(MediaType.APPLICATION_JSON)
                        .content(applicationJson(username(), email(), "StrongPass1", "DifferentPass1")))
                .andExpect(status().isBadRequest());
        assertEquals(0, applicationRepository.count());
    }

    @Test
    void existingAccountBlocksApplication() throws Exception {
        tokenFor(username(), "STUDENT");
        mockMvc.perform(post(APPLY).contentType(MediaType.APPLICATION_JSON)
                        .content(defaultApplicationJson()))
                .andExpect(status().isBadRequest());
        assertEquals(0, applicationRepository.count());
    }

    @Test
    void adminApprovalCreatesTrainerAccountAndGrantsDashboardAccess() throws Exception {
        long id = submitApplication();
        String adminToken = tokenFor("admin" + unique, "ADMIN");

        mockMvc.perform(put(REVIEW + "/" + id + "/approve").header("Authorization", auth(adminToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Verified credentials\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        User trainer = userRepository.findByUsername(username()).orElseThrow();
        assertEquals("TRAINER", trainer.getRole().getName());

        String loginBody = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email() + "\",\"password\":\"StrongPass1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TRAINER"))
                .andReturn().getResponse().getContentAsString();
        String token = loginBody.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(get("/api/trainer/dashboard").header("Authorization", auth(token)))
                .andExpect(status().isOk());
    }

    @Test
    void adminRejectionCreatesNoAccount() throws Exception {
        long id = submitApplication();
        String adminToken = tokenFor("admin" + unique, "ADMIN");

        mockMvc.perform(put(REVIEW + "/" + id + "/reject").header("Authorization", auth(adminToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Insufficient evidence\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        assertTrue(userRepository.findByUsername(username()).isEmpty());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + username() + "\",\"password\":\"StrongPass1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotListOrReviewApplications() throws Exception {
        long id = submitApplication();
        String studentToken = tokenFor("student" + unique, "STUDENT");

        mockMvc.perform(get(REVIEW).header("Authorization", auth(studentToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(REVIEW + "/" + id + "/approve").header("Authorization", auth(studentToken)))
                .andExpect(status().isForbidden());
        assertTrue(userRepository.findByUsername(username()).isEmpty());
    }

    @Test
    void trainerCannotReviewApplications() throws Exception {
        long id = submitApplication();
        String trainerToken = tokenFor("trainer" + unique, "TRAINER");

        mockMvc.perform(put(REVIEW + "/" + id + "/approve").header("Authorization", auth(trainerToken)))
                .andExpect(status().isForbidden());
        assertTrue(userRepository.findByUsername(username()).isEmpty());
    }

    @Test
    void approvalCannotOverwriteAnExistingAccountOrChangeItsRole() throws Exception {
        long id = submitApplication();
        String adminToken = tokenFor("admin" + unique, "ADMIN");
        // An account with the same username appears after the application was submitted.
        tokenFor(username(), "STUDENT");

        mockMvc.perform(put(REVIEW + "/" + id + "/approve").header("Authorization", auth(adminToken)))
                .andExpect(status().isBadRequest());

        assertEquals("STUDENT", userRepository.findByUsername(username()).orElseThrow().getRole().getName());
    }

    @Test
    void statusLookupRequiresTheMatchingEmail() throws Exception {
        long id = submitApplication();

        mockMvc.perform(get(APPLY + "/status").param("id", String.valueOf(id))
                        .param("email", "someone-else@example.test"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(APPLY + "/status").param("id", String.valueOf(id)).param("email", email()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));
    }
}
