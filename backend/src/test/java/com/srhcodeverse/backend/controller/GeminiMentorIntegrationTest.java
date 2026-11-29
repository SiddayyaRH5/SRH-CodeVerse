package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.exception.GeminiMentorException;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import com.srhcodeverse.backend.service.GeminiApiClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:geminimentor;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=gemini-mentor-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "gemini.enabled=true",
        "gemini.api.key=test-gemini-key-not-a-real-secret",
        "gemini.model=gemini-3.8-flash",
        "gemini.max-message-chars=80",
        "gemini.per-user-per-minute=20",
        "gemini.global-per-minute=100"
})
class GeminiMentorIntegrationTest {

    private static final String URL = "/api/ai/mentor/chat";

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtUtil jwtUtil;

    @MockitoBean private GeminiApiClient geminiApiClient;

    private String token;

    @BeforeEach
    void setUp() {
        when(geminiApiClient.chat(any(), anyList()))
                .thenReturn(new GeminiApiClient.Result("A real Gemini answer", 42));
        token = tokenFor("STUDENT");
    }

    private String tokenFor(String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(Role.builder().name(roleName).build()));
        String username = roleName.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder()
                .username(username)
                .email(username + "@test.dev")
                .passwordHash("not-used-in-tests")
                .role(role)
                .build());
        return jwtUtil.generateToken(username, roleName);
    }

    private String auth() { return "Bearer " + token; }

    @Test
    void statusEndpointReportsConfiguredWithoutLeakingKey() throws Exception {
        String body = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/ai/mentor/status").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.keyPresent").value(true))
                .andExpect(jsonPath("$.reason").value("configured"))
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("test-gemini-key"));
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blankMessageIsRejected() throws Exception {
        mockMvc.perform(post(URL).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void oversizedMessageIsRejected() throws Exception {
        String longMessage = "x".repeat(120);
        mockMvc.perform(post(URL).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"" + longMessage + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unsupportedActionIsRejected() throws Exception {
        mockMvc.perform(post(URL).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\",\"mentorAction\":\"ADMIN_MODE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void validRequestReturnsRealGeminiResponse() throws Exception {
        mockMvc.perform(post(URL).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Explain Java streams\",\"mentorAction\":\"explain\","
                                + "\"consentAccepted\":true,\"shareContext\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("A real Gemini answer"))
                .andExpect(jsonPath("$.source").value("gemini"))
                .andExpect(jsonPath("$.status").value("connected"))
                .andExpect(jsonPath("$.model").value("gemini-3.8-flash"))
                .andExpect(jsonPath("$.totalTokens").value(42));

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(geminiApiClient).chat(prompt.capture(), anyList());
        assertTrue(prompt.getValue().contains("Explain Java streams"));
        assertTrue(prompt.getValue().contains("Mentor action: explain"));
        assertFalse(prompt.getValue().contains("test-gemini-key"));
    }

    @Test
    void contextIsOnlySentWhenExplicitlyShared() throws Exception {
        mockMvc.perform(post(URL).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"debug this\",\"mentorAction\":\"debug\","
                                + "\"consentAccepted\":true,\"shareContext\":false,"
                                + "\"context\":{\"sourceCode\":\"SECRET_CODE_MARKER\"}}"))
                .andExpect(status().isOk());

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(geminiApiClient).chat(prompt.capture(), anyList());
        assertFalse(prompt.getValue().contains("SECRET_CODE_MARKER"));
    }

    @Test
    void sharedContextIsIncludedInPrompt() throws Exception {
        mockMvc.perform(post(URL).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"debug this\",\"mentorAction\":\"debug\","
                                + "\"consentAccepted\":true,\"shareContext\":true,"
                                + "\"context\":{\"sourceCode\":\"public class A {}\",\"programmingLanguage\":\"java\"}}"))
                .andExpect(status().isOk());

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(geminiApiClient).chat(prompt.capture(), anyList());
        assertTrue(prompt.getValue().contains("public class A {}"));
        assertTrue(prompt.getValue().contains("Programming language: java"));
    }

    @Test
    void providerQuotaErrorIsMappedWithoutRawDetails() throws Exception {
        when(geminiApiClient.chat(any(), anyList())).thenThrow(new GeminiMentorException(
                GeminiMentorException.Kind.QUOTA, HttpStatus.TOO_MANY_REQUESTS,
                "The free-tier AI limit has been reached. Please try again later or use local guidance."));
        mockMvc.perform(post(URL).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("free-tier")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("api-key"))));
    }
}
