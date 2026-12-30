package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.OtpChallenge;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.OtpChallengeRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import com.srhcodeverse.backend.service.OtpEmailSender;
import com.srhcodeverse.backend.service.OtpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:otprecovery;DB_CLOSE_DELAY=-1",
        "codeverse.rate-limit.enabled=false",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=otp-recovery-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=otp-recovery-hmac-secret-at-least-32-bytes"
})
class OtpRecoveryIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private OtpChallengeRepository challengeRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;

    @MockitoBean private OtpEmailSender emailSender;

    private String unique;
    private String email;
    private User user;

    @BeforeEach
    void setUp() {
        unique = UUID.randomUUID().toString().substring(0, 8);
        email = "recover-" + unique + "@example.test";
        if (roleRepository.findByName("STUDENT").isEmpty()) {
            roleRepository.save(Role.builder().name("STUDENT").build());
        }
        challengeRepository.deleteAll();
        userRepository.deleteAll();
        user = userRepository.save(User.builder()
                .username("recover" + unique)
                .email(email)
                .passwordHash(passwordEncoder.encode("OldPass1"))
                .role(roleRepository.findByName("STUDENT").orElseThrow())
                .build());
        clearInvocations(emailSender);
    }

    private String initiate() throws Exception {
        mockMvc.perform(post("/api/auth/recovery/initiate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("If an account exists")));
        ArgumentCaptor<String> otp = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).sendOtp(eq(email), eq("PASSWORD_RECOVERY"), otp.capture(), anyInt());
        return otp.getValue();
    }

    private String completeJson(String otp, String password) {
        return "{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\",\"newPassword\":\"" + password + "\"}";
    }

    @Test
    void unknownEmailReturnsSameGenericResponseAndSendsNothing() throws Exception {
        mockMvc.perform(post("/api/auth/recovery/initiate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unknown-" + unique + "@example.test\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("If an account exists")));
        verify(emailSender, never()).sendOtp(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void correctOtpChangesPasswordWithBcryptAndInvalidatesOldPassword() throws Exception {
        String otp = initiate();
        mockMvc.perform(post("/api/auth/recovery/complete").contentType(MediaType.APPLICATION_JSON)
                        .content(completeJson(otp, "NewPass1")))
                .andExpect(status().isOk());
        User updated = userRepository.findByEmail(email).orElseThrow();
        assertTrue(passwordEncoder.matches("NewPass1", updated.getPasswordHash()));
        assertFalse(passwordEncoder.matches("OldPass1", updated.getPasswordHash()));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user.getUsername() + "\",\"password\":\"OldPass1\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user.getUsername() + "\",\"password\":\"NewPass1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists());
    }

    @Test
    void recoveryOtpCannotBeReusedAndOutstandingChallengesAreInvalidated() throws Exception {
        String otp = initiate();
        mockMvc.perform(post("/api/auth/recovery/complete").contentType(MediaType.APPLICATION_JSON)
                        .content(completeJson(otp, "NewPass1"))).andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/recovery/complete").contentType(MediaType.APPLICATION_JSON)
                        .content(completeJson(otp, "Another1"))).andExpect(status().isBadRequest());
        assertTrue(challengeRepository.findByEmailAndConsumedAtIsNull(email).isEmpty());
    }

    @Test
    void incorrectAndExpiredRecoveryOtpAreRejected() throws Exception {
        String otp = initiate();
        mockMvc.perform(post("/api/auth/recovery/complete").contentType(MediaType.APPLICATION_JSON)
                        .content(completeJson("000000", "NewPass1"))).andExpect(status().isBadRequest());
        OtpChallenge challenge = challengeRepository
                .findFirstByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                        email, OtpService.PURPOSE_RECOVERY).orElseThrow();
        challenge.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        challengeRepository.save(challenge);
        mockMvc.perform(post("/api/auth/recovery/complete").contentType(MediaType.APPLICATION_JSON)
                        .content(completeJson(otp, "NewPass1"))).andExpect(status().isBadRequest());
        assertTrue(passwordEncoder.matches("OldPass1", userRepository.findByEmail(email).orElseThrow().getPasswordHash()));
    }

    @Test
    void passwordChangeInvalidatesPreviouslyIssuedJwt() throws Exception {
        String token = jwtUtil.generateToken(user.getUsername(), "STUDENT", user.getTokenVersion());
        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        String otp = initiate();
        mockMvc.perform(post("/api/auth/recovery/complete").contentType(MediaType.APPLICATION_JSON)
                        .content(completeJson(otp, "NewPass1"))).andExpect(status().isOk());

        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void normalLoginWorksWithoutOtp() throws Exception {
        verifyNoInteractions(emailSender);
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user.getUsername() + "\",\"password\":\"OldPass1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.role").value("STUDENT"));
        assertTrue(challengeRepository.findByEmailAndConsumedAtIsNull(email).isEmpty());
    }
}
