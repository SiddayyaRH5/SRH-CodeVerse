package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.GeminiMentorConfig;
import com.srhcodeverse.backend.exception.GeminiMentorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the Groq request contract and sanitized error mapping without live calls. */
class GroqApiClientTest {

    private GeminiMentorConfig config;
    private GroqApiClient client;

    @BeforeEach
    void setUp() throws Exception {
        config = new GeminiMentorConfig();
        set("groqEnabled", true);
        set("groqApiKey", "test-groq-key-not-a-real-secret");
        client = new GroqApiClient(config);
    }

    private void set(String name, Object value) throws Exception {
        Field field = GeminiMentorConfig.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(config, value);
    }

    @Test
    void payloadUsesChatCompletionsContractAndBoundedHistory() {
        Map<String, Object> payload = client.buildPayload("current", List.of(
                Map.of("role", "user", "content", "earlier"),
                Map.of("role", "assistant", "content", "answer")));
        assertEquals("openai/gpt-oss-20b", payload.get("model"));
        assertEquals(700, payload.get("max_tokens"));
        @SuppressWarnings("unchecked")
        List<Map<String, String>> messages = (List<Map<String, String>>) payload.get("messages");
        assertEquals(4, messages.size());
        assertEquals("system", messages.get(0).get("role"));
        assertTrue(messages.get(0).get("content").contains("SRH CodeVerse"));
        assertEquals("user", messages.get(3).get("role"));
        assertEquals("current", messages.get(3).get("content"));
        assertFalse(payload.toString().contains("test-groq-key-not-a-real-secret"));

        @SuppressWarnings("unchecked")
        List<Map<String, String>> bounded = (List<Map<String, String>>) client.buildPayload(
                "current", java.util.stream.IntStream.range(0, 20)
                        .mapToObj(i -> Map.of("role", "user", "content", "old-" + i))
                        .toList()).get("messages");
        assertEquals(10, bounded.size()); // system + last 8 turns + current question
        assertEquals("old-19", bounded.get(8).get("content"));
        assertEquals("current", bounded.get(9).get("content"));
    }

    @Test
    void parsesChoiceContentAndRejectsEmptyResponses() {
        Map<String, Object> response = Map.of("choices", List.of(
                Map.of("message", Map.of("role", "assistant", "content", "  A useful answer  "))));
        assertEquals("A useful answer", client.parse(response).text());

        assertThrows(GeminiMentorException.class, () -> client.parse(Map.of("choices", List.of())));
    }

    @Test
    void placeholderKeyIsNotAcceptedAsConfigured() throws Exception {
        set("groqApiKey", "REPLACE_WITH_FREE_TIER_GROQ_KEY_NEVER_COMMIT");
        assertFalse(config.hasGroqKey());
        GeminiMentorException error = assertThrows(GeminiMentorException.class,
                () -> client.chat("hello", List.of()));
        assertEquals(GeminiMentorException.Kind.CONFIGURATION, error.getKind());
        assertFalse(error.getPublicMessage().contains("REPLACE_WITH"));
    }

    @Test
    void configurationFlagCanDisableTheProvider() throws Exception {
        set("groqEnabled", false);
        GeminiMentorException error = assertThrows(GeminiMentorException.class,
                () -> client.chat("hello", List.of()));
        assertEquals(GeminiMentorException.Kind.CONFIGURATION, error.getKind());
    }
}
