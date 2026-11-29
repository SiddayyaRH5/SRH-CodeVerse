package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP-level acceptance for the FAQ-first mentor with no provider configured. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hybridmentor;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=hybrid-mentor-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "groq.enabled=false",
        "gemini.enabled=false",
        "ai.provider=groq",
        "ai.fallback-mode=faq"
})
class MentorControllerIntegrationTest {

    private static final String ASK = "/api/ai/mentor/ask";

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtUtil jwtUtil;

    private String token;

    @BeforeEach
    void setUp() {
        Role role = roleRepository.findByName("STUDENT")
                .orElseGet(() -> roleRepository.save(Role.builder().name("STUDENT").build()));
        String username = "student_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder()
                .username(username)
                .email(username + "@test.dev")
                .passwordHash("not-used-in-tests")
                .role(role)
                .build());
        token = jwtUtil.generateToken(username, "STUDENT");
    }

    private String auth() { return "Bearer " + token; }

    @Test
    void askEndpointRejectsUnauthenticatedRequests() throws Exception {
        mockMvc.perform(post(ASK).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Explain SQL joins.\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void topicsEndpointRejectsUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/ai/mentor/topics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedFaqAnswerIsLabelledBuiltInWithoutAnyProvider() throws Exception {
        String body = mockMvc.perform(post(ASK).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Explain SQL joins.\",\"consentAccepted\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("faq"))
                .andExpect(jsonPath("$.label").value("Built-in answer"))
                .andExpect(jsonPath("$.category").value("SQL"))
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("INNER JOIN"));
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("Gemini"));
    }

    @Test
    void unknownQuestionReturnsSuggestionsWithoutInventingAnAnswer() throws Exception {
        mockMvc.perform(post(ASK).header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"What is the price of Bitcoin in 2031?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("faq"))
                .andExpect(jsonPath("$.suggestions[0]").exists());
    }

    @Test
    void statusReportsNoLiveProviderAndNoSecret() throws Exception {
        String body = mockMvc.perform(get("/api/ai/mentor/status").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groqConfigured").value(false))
                .andExpect(jsonPath("$.geminiConfigured").value(false))
                .andExpect(jsonPath("$.provider").value("groq"))
                .andExpect(jsonPath("$.fallbackMode").value("faq"))
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("apiKey"));
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("REPLACE_WITH"));
    }

    @Test
    void topicsEndpointListsCategoriesAndSuggestions() throws Exception {
        mockMvc.perform(get("/api/ai/mentor/topics").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[0]").exists())
                .andExpect(jsonPath("$.suggestions[0]").exists());
    }
}
