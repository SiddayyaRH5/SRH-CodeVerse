package com.srhcodeverse.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import com.srhcodeverse.backend.service.OtpEmailSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:loginflow;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=login-flow-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=otp-recovery-hmac-secret-at-least-32-bytes"
})
class AuthLoginIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;

    @MockitoBean private OtpEmailSender emailSender;

    private User user;

    @BeforeEach
    void setUp() {
        if (roleRepository.findByName("STUDENT").isEmpty()) {
            roleRepository.save(Role.builder().name("STUDENT").build());
        }
        userRepository.deleteAll();
        user = userRepository.save(User.builder()
                .username("alice")
                .email("alice@example.com")
                .passwordHash(passwordEncoder.encode("SecretPass1"))
                .role(roleRepository.findByName("STUDENT").orElseThrow())
                .build());
    }

    private String loginBody(String identifier, String password) {
        return "{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void loginWithUsernameUsingIdentifierContract() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("alice", "SecretPass1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void loginWithEmailUsingIdentifierContract() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("alice@example.com", "SecretPass1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void loginWithIncorrectPasswordReturnsGenericError() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("alice", "wrong-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void unknownUsernameReturnsGenericError() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("ghost", "SecretPass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void unknownEmailReturnsGenericError() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("ghost@example.com", "SecretPass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void emptyIdentifierIsRejected() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"SecretPass1\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void emptyPasswordIsRejected() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"alice\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void emailLookupIsCaseInsensitive() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"ALICE@Example.COM\",\"password\":\"SecretPass1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void usernameLookupIsCaseSensitive() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("Alice", "SecretPass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void identifierIsTrimmed() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("  alice  ", "SecretPass1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void legacyUsernameFieldStillSupported() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"SecretPass1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void suspendedAccountCannotAuthenticate() throws Exception {
        User suspended = userRepository.save(User.builder()
                .username("suspended")
                .email("suspended@example.com")
                .passwordHash(passwordEncoder.encode("SecretPass1"))
                .role(user.getRole())
                .status("SUSPENDED")
                .build());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(suspended.getUsername(), "SecretPass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void emailIdentifierTakesPrecedenceOverUsernameCollision() throws Exception {
        // "shared@example.com" is both a username of one account and the email of another.
        userRepository.save(User.builder()
                .username("shared@example.com")
                .email("by-username@example.com")
                .passwordHash(passwordEncoder.encode("ByUsernamePass1"))
                .role(user.getRole())
                .build());
        User byEmail = userRepository.save(User.builder()
                .username("holder")
                .email("shared@example.com")
                .passwordHash(passwordEncoder.encode("HolderPass1"))
                .role(user.getRole())
                .build());

        // The email-shaped identifier resolves to the account registered with that email.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("shared@example.com", "HolderPass1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("holder"));
        // The colliding username cannot be used through the email-shaped identifier.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("shared@example.com", "ByUsernamePass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void googleOAuthInitiationStillRedirects() throws Exception {
        mockMvc.perform(get("/api/auth/login/oauth2/google"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void githubOAuthInitiationStillRedirects() throws Exception {
        mockMvc.perform(get("/api/auth/login/oauth2/github"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void tokenFromLoginIsValidAndMatchesUser() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("alice", "SecretPass1")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = new ObjectMapper().readTree(result.getResponse().getContentAsString());
        String token = body.get("token").asText();
        assertNotNull(token);
        assertEquals("alice", jwtUtil.extractUsername(token));
        assertEquals("STUDENT", jwtUtil.extractRole(token));
    }
}
