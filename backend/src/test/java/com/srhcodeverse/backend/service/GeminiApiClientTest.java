package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.GeminiMentorConfig;
import com.srhcodeverse.backend.dto.GeminiMentorRequest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Verifies the documented Interactions REST contract without live API calls. */
class GeminiApiClientTest {

    private GeminiMentorConfig config() {
        GeminiMentorConfig config = mock(GeminiMentorConfig.class);
        when(config.model()).thenReturn("gemini-3.8-flash");
        when(config.maxOutputTokens()).thenReturn(700);
        return config;
    }

    @Test
    void placeholderKeyAndInvalidModelAreNotTreatedAsConfigured() throws Exception {
        GeminiMentorConfig config = new GeminiMentorConfig();
        Field key = GeminiMentorConfig.class.getDeclaredField("apiKey");
        Field enabled = GeminiMentorConfig.class.getDeclaredField("enabled");
        Field model = GeminiMentorConfig.class.getDeclaredField("model");
        key.setAccessible(true); enabled.setAccessible(true); model.setAccessible(true);
        enabled.set(config, true);
        key.set(config, "REPLACE_WITH_FREE_TIER_API_KEY_NEVER_COMMIT");
        model.set(config, "gemini-3.8-flash");
        assertFalse(config.isConfigured());
        assertEquals("api_key_missing", config.statusReason());

        key.set(config, "a-real-looking-test-key");
        model.set(config, "INVALID MODEL!");
        assertFalse(config.isConfigured());
        assertEquals("invalid_configuration", config.statusReason());
    }

    @Test
    void payloadUsesInteractionsContractAndHeaderSafeKey() {
        GeminiApiClient client = new GeminiApiClient(config());
        List<GeminiMentorRequest.Turn> history = List.of(
                new GeminiMentorRequest.Turn("user", "earlier question"),
                new GeminiMentorRequest.Turn("mentor", "earlier answer"));

        Map<String, Object> payload = client.buildPayload("current question", history);

        assertEquals("gemini-3.8-flash", payload.get("model"));
        assertEquals(false, payload.get("store"));
        assertTrue(payload.get("system_instruction").toString().contains("SRH CodeVerse"));
        assertTrue(payload.containsKey("generation_config"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) payload.get("input");
        assertEquals(3, steps.size());
        assertEquals("user_input", steps.get(0).get("type"));
        assertEquals("model_output", steps.get(1).get("type"));
        assertEquals("user_input", steps.get(2).get("type"));
        assertFalse(payload.toString().contains("x-goog-api-key"));
    }

    @Test
    void responseParserExtractsTextFromModelOutputSteps() {
        GeminiApiClient client = new GeminiApiClient(config());
        Map<String, Object> step = Map.of(
                "type", "model_output",
                "content", List.of(Map.of("type", "text", "text", "A real answer")));
        Map<String, Object> response = Map.of(
                "steps", List.of(step),
                "usage", Map.of("total_tokens", 17));

        GeminiApiClient.Result result = client.parse(response);

        assertEquals("A real answer", result.text());
        assertEquals(17, result.totalTokens());
    }
}
