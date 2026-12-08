package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.repository.OtpChallengeRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.service.OtpEmailSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:otpratelimit;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=otp-rate-limit-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=otp-rate-limit-hmac-secret-at-least-32-bytes",
        "otp.resend-cooldown-seconds=0",
        "otp.max-sends-per-hour=2"
})
class OtpRateLimitIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private OtpChallengeRepository challengeRepository;

    @MockitoBean private OtpEmailSender emailSender;

    private String email;

    @BeforeEach
    void setUp() {
        email = "limit-" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
        if (roleRepository.findByName("STUDENT").isEmpty()) {
            roleRepository.save(Role.builder().name("STUDENT").build());
        }
        challengeRepository.deleteAll();
        userRepository.deleteAll();
        clearInvocations(emailSender);
    }

    @Test
    void hourlySendLimitIsEnforcedAcrossResends() throws Exception {
        String body = "{\"username\":\"limituser" + email.hashCode() + "\",\"email\":\"" + email
                + "\",\"password\":\"StrongPass1\"}";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted());
        mockMvc.perform(post("/api/auth/otp/resend").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(post("/api/auth/otp/resend").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isTooManyRequests());
        verify(emailSender, times(2)).sendOtp(eq(email), eq("REGISTRATION"), anyString(), anyInt());
    }
}
