package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.OtpChallenge;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.OtpChallengeRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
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
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:otpregistration;DB_CLOSE_DELAY=-1",
        "codeverse.rate-limit.enabled=false",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=otp-registration-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=otp-registration-hmac-secret-at-least-32-bytes",
        "otp.resend-cooldown-seconds=60"
})
class OtpRegistrationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private OtpChallengeRepository challengeRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private OtpService otpService;

    @MockitoBean private OtpEmailSender emailSender;

    private String unique;

    @BeforeEach
    void setUp() {
        unique = UUID.randomUUID().toString().substring(0, 8);
        if (roleRepository.findByName("STUDENT").isEmpty()) {
            roleRepository.save(Role.builder().name("STUDENT").build());
        }
        clearAll();
    }

    private void clearAll() {
        challengeRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String email() { return "otp-" + unique + "@example.test"; }
    private String username() { return "otpuser" + unique; }
    private String registerJson() {
        return "{\"username\":\"" + username() + "\",\"email\":\"" + email()
                + "\",\"password\":\"StrongPass1\"}";
    }

    private String requestAndCaptureOtp() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.expiresInSeconds").value(300))
                .andExpect(jsonPath("$.token").doesNotExist());
        ArgumentCaptor<String> otp = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).sendOtp(eq(email()), eq("REGISTRATION"),
                otp.capture(), anyInt());
        return otp.getValue();
    }

    private String verifyJson(String otp) {
        return "{\"email\":\"" + email() + "\",\"otp\":\"" + otp + "\"}";
    }

    @Test
    void registrationSendsOtpButDoesNotActivateAccountOrIssueToken() throws Exception {
        requestAndCaptureOtp();
        assertTrue(userRepository.findByEmail(email()).isEmpty());
        assertFalse(challengeRepository.findByEmailAndConsumedAtIsNull(email()).isEmpty());
    }

    @Test
    void correctOtpCreatesStudentAccountAndReturnsJwt() throws Exception {
        String otp = requestAndCaptureOtp();
        mockMvc.perform(post("/api/auth/otp/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(verifyJson(otp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.role").value("STUDENT"));
        User user = userRepository.findByEmail(email()).orElseThrow();
        assertEquals("STUDENT", user.getRole().getName());
        assertTrue(passwordEncoder.matches("StrongPass1", user.getPasswordHash()));
    }

    @Test
    void incorrectOtpDoesNotCreateAccount() throws Exception {
        requestAndCaptureOtp();
        mockMvc.perform(post("/api/auth/otp/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(verifyJson("000000")))
                .andExpect(status().isBadRequest());
        assertTrue(userRepository.findByEmail(email()).isEmpty());
    }

    @Test
    void expiredOtpIsRejected() throws Exception {
        requestAndCaptureOtp();
        OtpChallenge challenge = challengeRepository
                .findFirstByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                        email(), OtpService.PURPOSE_REGISTRATION).orElseThrow();
        challenge.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        challengeRepository.save(challenge);
        mockMvc.perform(post("/api/auth/otp/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(verifyJson("123456")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("expired")));
    }

    @Test
    void maximumAttemptsAreEnforced() throws Exception {
        requestAndCaptureOtp();
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/otp/verify").contentType(MediaType.APPLICATION_JSON)
                            .content(verifyJson("999999")))
                    .andExpect(status().isBadRequest());
        }
        assertTrue(userRepository.findByEmail(email()).isEmpty());
        assertTrue(challengeRepository.findByEmailAndConsumedAtIsNull(email()).isEmpty());
    }

    @Test
    void resendCooldownIsEnforced() throws Exception {
        requestAndCaptureOtp();
        mockMvc.perform(post("/api/auth/otp/resend").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email() + "\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void successfulOtpCannotBeReused() throws Exception {
        String otp = requestAndCaptureOtp();
        mockMvc.perform(post("/api/auth/otp/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(verifyJson(otp))).andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/otp/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(verifyJson(otp))).andExpect(status().isBadRequest());
        assertEquals(1, userRepository.count());
    }

    @Test
    void duplicateEmailAndUsernameAreRejectedBeforeOtp() throws Exception {
        Role student = roleRepository.findByName("STUDENT").orElseThrow();
        userRepository.save(User.builder().username("existing" + unique)
                .email("existing-" + unique + "@example.test")
                .passwordHash(passwordEncoder.encode("pass")).role(student).build());

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username() + "\",\"email\":\"existing-"
                                + unique + "@example.test\",\"password\":\"StrongPass1\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"existing" + unique + "\",\"email\":\"" + email()
                                + "\",\"password\":\"StrongPass1\"}"))
                .andExpect(status().isConflict());
        verify(emailSender, never()).sendOtp(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void concurrentVerificationCreatesOnlyOneAccount() throws Exception {
        String otp = requestAndCaptureOtp();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            var a = pool.submit(() -> { start.await(); return otpService.verifyRegistration(email(), otp); });
            var b = pool.submit(() -> { start.await(); return otpService.verifyRegistration(email(), otp); });
            start.countDown();
            var ra = a.get();
            var rb = b.get();
            assertNotNull(ra.getToken());
            assertNotNull(rb.getToken());
            assertEquals(1, userRepository.count());
        } catch (Exception ex) {
            // One failure is expected when the losing thread observes a consumed challenge.
            assertEquals(1, userRepository.count());
        } finally {
            pool.shutdownNow();
        }
    }
}
