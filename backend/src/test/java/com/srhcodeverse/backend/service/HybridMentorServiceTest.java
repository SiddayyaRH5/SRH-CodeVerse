package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.GeminiMentorConfig;
import com.srhcodeverse.backend.dto.GeminiMentorRequest;
import com.srhcodeverse.backend.dto.MentorAnswer;
import com.srhcodeverse.backend.exception.GeminiMentorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Verifies unified FAQ-first routing, consent gating, fallback and throttling. */
class HybridMentorServiceTest {

    private GeminiMentorConfig config;
    private GroqApiClient groq;
    private GeminiApiClient gemini;
    private HybridMentorService service;

    @BeforeEach
    void setUp() throws Exception {
        config = new GeminiMentorConfig();
        set("freeTierOnly", true);
        set("perUserPerMinute", 20);
        set("globalPerMinute", 100);
        set("maxMessageChars", 2000);
        set("maxHistoryTurns", 8);
        set("maxHistoryChars", 8000);
        set("aiProvider", "groq");
        set("aiFallbackMode", "faq");
        groq = mock(GroqApiClient.class);
        gemini = mock(GeminiApiClient.class);
        service = new HybridMentorService(config, groq, gemini, new MentorFaqService());
    }

    private void set(String name, Object value) throws Exception {
        Field field = GeminiMentorConfig.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(config, value);
    }

    private GeminiMentorRequest request(String message, boolean consent, boolean share) {
        GeminiMentorRequest request = new GeminiMentorRequest();
        request.setMessage(message);
        request.setConsentAccepted(consent);
        request.setShareContext(share);
        return request;
    }

    @Test
    void faqAnswerIsReturnedWithoutAnyProviderConfigurationOrConsent() {
        MentorAnswer answer = service.ask("student-1", request("Explain SQL joins.", false, false));
        assertEquals("faq", answer.getSource());
        assertEquals("Built-in answer", answer.getLabel());
        assertEquals("SQL", answer.getCategory());
        assertTrue(answer.getAnswer().contains("INNER JOIN"));
        verify(groq, never()).chat(any(), anyList());
        verify(gemini, never()).chat(any(), anyList());
    }

    @Test
    void unknownQuestionReturnsSuggestionsInsteadOfInventedText() {
        MentorAnswer answer = service.ask("student-2", request("What is the price of Bitcoin in 2031?", false, false));
        assertEquals("faq", answer.getSource());
        assertFalse(answer.getAnswer().contains("2031"));
        assertFalse(answer.getSuggestions().isEmpty());
    }

    @Test
    void groqIsUsedOnlyWithConsentAndConfiguration() throws Exception {
        set("groqEnabled", true);
        set("groqApiKey", "test-key-not-real");
        when(groq.chat(any(), anyList())).thenReturn(new GroqApiClient.Result("A live Groq answer"));

        verify(groq, never()).chat(any(), anyList());
        MentorAnswer withConsent = service.ask("student-3", request("Explain React hooks.", true, false));
        assertEquals("groq", withConsent.getSource());
        assertEquals("Groq · live AI", withConsent.getLabel());
        assertEquals("A live Groq answer", withConsent.getAnswer());
        assertEquals("openai/gpt-oss-20b", withConsent.getModel());
    }

    @Test
    void geminiProviderCanBeSelectedWithoutRewritingTheChatbot() throws Exception {
        set("aiProvider", "gemini");
        set("enabled", true);
        set("apiKey", "test-key-not-real");
        when(gemini.chat(any(), anyList())).thenReturn(new GeminiApiClient.Result("A live Gemini answer", 7));

        MentorAnswer answer = service.ask("student-4", request("Explain Java OOP.", true, false));
        assertEquals("gemini", answer.getSource());
        assertEquals("Gemini · live AI", answer.getLabel());
        assertEquals("gemini-3.8-flash", answer.getModel());
        verify(groq, never()).chat(any(), anyList());
    }

    @Test
    void providerFailureFallsBackToBuiltInAnswerWithHonestNotice() throws Exception {
        set("groqEnabled", true);
        set("groqApiKey", "test-key-not-real");
        when(groq.chat(any(), anyList())).thenThrow(new GeminiMentorException(
                GeminiMentorException.Kind.QUOTA, HttpStatus.TOO_MANY_REQUESTS,
                "Free-tier AI limit reached. Local guidance is available."));

        MentorAnswer answer = service.ask("student-5", request("Explain SQL joins.", true, false));
        assertEquals("faq", answer.getSource());
        assertTrue(answer.getNotice().contains("Live AI is unavailable"));
        assertTrue(answer.getAnswer().contains("INNER JOIN"));
    }

    @Test
    void fallbackCanBeDisabledToFailClosed() throws Exception {
        set("groqEnabled", true);
        set("groqApiKey", "test-key-not-real");
        set("aiFallbackMode", "none");
        when(groq.chat(any(), anyList())).thenThrow(new GeminiMentorException(
                GeminiMentorException.Kind.PROVIDER, HttpStatus.BAD_GATEWAY, "Provider unavailable."));

        GeminiMentorException error = assertThrows(GeminiMentorException.class,
                () -> service.ask("student-6", request("Explain SQL joins.", true, false)));
        assertEquals(GeminiMentorException.Kind.PROVIDER, error.getKind());
    }

    @Test
    void invalidAndOversizedMessagesAreRejected() throws Exception {
        set("maxMessageChars", 20);
        assertThrows(GeminiMentorException.class, () -> service.ask("student-7", request("   ", false, false)));
        GeminiMentorException error = assertThrows(GeminiMentorException.class,
                () -> service.ask("student-7", request("x".repeat(21), false, false)));
        assertEquals(GeminiMentorException.Kind.INVALID_REQUEST, error.getKind());
    }

    @Test
    void perUserRateLimitIsEnforced() throws Exception {
        set("perUserPerMinute", 1);
        HybridMentorService limited = new HybridMentorService(config, groq, gemini, new MentorFaqService());
        limited.ask("limited-user", request("Explain SQL joins.", false, false));
        GeminiMentorException error = assertThrows(GeminiMentorException.class,
                () -> limited.ask("limited-user", request("Explain React hooks.", false, false)));
        assertEquals(GeminiMentorException.Kind.QUOTA, error.getKind());
        assertNotNull(error.getPublicMessage());
    }

    @Test
    void historyIsBoundedByConfiguredLimits() throws Exception {
        set("groqEnabled", true);
        set("groqApiKey", "test-key-not-real");
        set("maxHistoryTurns", 2);
        when(groq.chat(any(), anyList())).thenReturn(new GroqApiClient.Result("answer"));
        GeminiMentorRequest request = request("question", true, false);
        request.setHistory(List.of(
                new GeminiMentorRequest.Turn("user", "oldest"),
                new GeminiMentorRequest.Turn("mentor", "old answer"),
                new GeminiMentorRequest.Turn("user", "recent")));

        service.ask("student-8", request);
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<List<Map<String, String>>> captor =
                org.mockito.ArgumentCaptor.forClass(List.class);
        verify(groq).chat(any(), captor.capture());
        assertEquals(2, captor.getValue().size());
        assertEquals("recent", captor.getValue().get(1).get("content"));
    }
}
