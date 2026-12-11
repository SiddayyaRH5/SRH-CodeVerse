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
import java.util.Locale;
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
    void greetingProducesDirectConversationNotArbitraryFaq() {
        MentorAnswer answer = service.ask("student-greeting", request("hi", false, false));
        assertEquals("faq", answer.getSource());
        assertTrue(answer.getAnswer().toLowerCase(Locale.ROOT).contains("hello"));
        assertTrue(answer.getAnswer().contains("SRH CodeVerse AI Mentor"));
        assertTrue(answer.getAnswer().contains("What would you like to learn today?"));
        assertFalse(answer.getAnswer().contains("Linked List"));
        assertFalse(answer.getAnswer().contains("Java solutions"));
        assertFalse(answer.getAnswer().contains("iteration"));
    }

    @Test
    void generalConversationAndConceptIntentAreMatched() {
        assertTrue(service.ask("student-conversation", request("Good morning", false, false)).getAnswer().contains("Hello!"));
        assertTrue(service.ask("student-conversation", request("Thank you", false, false)).getAnswer().contains("welcome"));
        assertTrue(service.ask("student-conversation", request("Who are you?", false, false)).getAnswer().contains("SRH CodeVerse AI Mentor"));
        assertTrue(service.ask("student-conversation", request("What can you help me with?", false, false)).getAnswer().contains("Java"));
        MentorAnswer inheritance = service.ask("student-conversation", request("What is inheritance?", false, false));
        assertEquals("Java", inheritance.getCategory());
        assertTrue(inheritance.getAnswer().toLowerCase(Locale.ROOT).contains("inheritance"));
    }

    @Test
    void unknownQuestionDoesNotReturnUnrelatedFaq() {
        MentorAnswer answer = service.ask("student-unknown", request("What is the airspeed velocity of an unladen swallow?", false, false));
        assertTrue(answer.getAnswer().toLowerCase(Locale.ROOT).contains("clarify"));
        assertFalse(answer.getAnswer().contains("INNER JOIN"));
        assertFalse(answer.getAnswer().contains("Linked List"));
        assertFalse(answer.getAnswer().contains("Java OOP"));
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

    @Test
    void liveProvidersReceiveActualMentorActionAndOnlyExplicitlySharedCurrentProblemContext() throws Exception {
        set("groqEnabled", true);
        set("groqApiKey", "test-key-not-real");
        when(groq.chat(any(), anyList())).thenReturn(new GroqApiClient.Result("answer"));
        GeminiMentorRequest request = request("Get a hint", true, true);
        request.setMentorAction("hint");
        GeminiMentorRequest.MentorContext context = new GeminiMentorRequest.MentorContext();
        context.setProblemTitle("Reverse Linked List");
        context.setProblemStatement("Reverse links. Constraints: n <= 1000. Example: 1 2 3 -> 3 2 1.");
        context.setProgrammingLanguage("java");
        context.setSourceCode("class Solution { }");
        context.setExecutionResult("FAILED test 1");
        context.setCompilerError("compiler diagnostic");
        context.setSelectedContext("selected lines");
        request.setContext(context);

        service.ask("student-prompt", request);

        org.mockito.ArgumentCaptor<String> promptCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(groq).chat(promptCaptor.capture(), anyList());
        String prompt = promptCaptor.getValue();
        assertTrue(prompt.contains("[Mentor action]\nhint"));
        assertTrue(prompt.contains("[Current user request]\nGet a hint"));
        assertTrue(prompt.contains("Reverse Linked List"));
        assertTrue(prompt.contains("n <= 1000"));
        assertTrue(prompt.contains("[Programming language]\njava"));
        assertTrue(prompt.contains("[Current source code]\nclass Solution { }"));
        assertTrue(prompt.contains("[Reported execution result]\nFAILED test 1"));
        assertTrue(prompt.contains("[Reported compiler error]\ncompiler diagnostic"));
        assertTrue(prompt.contains("[Selected problem additional context]\nselected lines"));
        assertTrue(prompt.contains("progressive hints"));
    }

    @Test
    void explicitHintCannotBeReroutedToGreetingAndUsesOnlySharedCurrentProblem() throws Exception {
        GeminiMentorRequest request = request("hi", true, true); // explicit action wins over accidental greeting text
        request.setMentorAction("hint");
        GeminiMentorRequest.MentorContext context = new GeminiMentorRequest.MentorContext();
        context.setProblemTitle("Two Sum");
        context.setProblemStatement("""
                Given an array of integers nums and an integer target, return indices of two array elements whose sum equals target.
                Constraints:
                2 <= nums.length <= 10^4
                -10^9 <= nums[i] <= 10^9
                Examples:
                nums = [2,7,11,15], target = 9 -> [0,1]
                """);
        context.setProgrammingLanguage("java");
        context.setSourceCode("class Solution { }");
        context.setExecutionResult("FAILED");
        context.setCompilerError("reported error");
        request.setContext(context);

        MentorAnswer answer = service.ask("student-two-sum", request);

        assertTrue(answer.getAnswer().contains("Hints for Two Sum"));
        assertTrue(answer.getAnswer().toLowerCase(Locale.ROOT).contains("array"));
        assertTrue(answer.getAnswer().contains("target"));
        assertTrue(answer.getAnswer().toLowerCase(Locale.ROOT).contains("complement"));
        assertTrue(answer.getAnswer().contains("java"));
        assertTrue(answer.getAnswer().contains("2 <= nums.length <= 10^4"));
        assertTrue(answer.getAnswer().contains("nums = [2,7,11,15], target = 9"));
        assertTrue(answer.getAnswer().contains("[0,1]"));
        assertFalse(answer.getAnswer().contains("What would you like to learn today?"));
        verify(groq, never()).chat(any(), anyList());
    }

    @Test
    void explicitBuiltInDebugOptimizeAndExplainUseSuppliedCurrentContext() {
        GeminiMentorRequest debug = request("hi", true, true);
        debug.setMentorAction("debug");
        GeminiMentorRequest.MentorContext debugContext = new GeminiMentorRequest.MentorContext();
        debugContext.setProblemTitle("Two Sum");
        debugContext.setProgrammingLanguage("java");
        debugContext.setSourceCode("public int[] twoSum() { int x = ; return new int[0]; }");
        debugContext.setCompilerError("Main.java:1 error: illegal start of expression");
        debugContext.setExecutionResult("FAILED test 1");
        debug.setContext(debugContext);
        String debugAnswer = service.ask("student-debug", debug).getAnswer();
        assertTrue(debugAnswer.contains("Debug review for Two Sum"));
        assertTrue(debugAnswer.contains("int x = ;"));
        assertTrue(debugAnswer.contains("illegal start of expression"));
        assertTrue(debugAnswer.contains("FAILED test 1"));
        assertFalse(debugAnswer.contains("What would you like to learn today?"));

        GeminiMentorRequest optimize = request("hi", true, true);
        optimize.setMentorAction("optimize");
        GeminiMentorRequest.MentorContext optimizeContext = new GeminiMentorRequest.MentorContext();
        optimizeContext.setProblemTitle("Two Sum");
        optimizeContext.setProblemStatement("Find two array elements whose sum equals target. Constraints: n <= 10000");
        optimizeContext.setProgrammingLanguage("java");
        optimizeContext.setSourceCode("for (int i=0;i<n;i++) { for (int j=i+1;j<n;j++) { if (nums[i]+nums[j]==target) return nums; } }");
        optimize.setContext(optimizeContext);
        String optimizeAnswer = service.ask("student-optimize", optimize).getAnswer();
        assertTrue(optimizeAnswer.contains("Optimization review for Two Sum"));
        assertTrue(optimizeAnswer.contains("nums[i]+nums[j]"));
        assertTrue(optimizeAnswer.toLowerCase(Locale.ROOT).contains("nested loops") || optimizeAnswer.toLowerCase(Locale.ROOT).contains("outer scan"));
        assertTrue(optimizeAnswer.contains("Time complexity"));
        assertTrue(optimizeAnswer.contains("Space complexity"));
        assertTrue(optimizeAnswer.contains("not executed or profiled"));
        assertFalse(optimizeAnswer.contains("What would you like to learn today?"));

        GeminiMentorRequest explain = request("hi", true, true);
        explain.setMentorAction("concept");
        GeminiMentorRequest.MentorContext explainContext = new GeminiMentorRequest.MentorContext();
        explainContext.setProblemTitle("Two Sum");
        explainContext.setProblemStatement("Find two indices. Constraints: exactly one answer. Examples: [2,7], target 9 -> [0,1].");
        explainContext.setProgrammingLanguage("java");
        explainContext.setSourceCode("class Solution { }");
        explainContext.setExecutionResult("1 passed");
        explain.setContext(explainContext);
        String explainAnswer = service.ask("student-explain", explain).getAnswer();
        assertTrue(explainAnswer.contains("Two Sum"));
        assertTrue(explainAnswer.contains("Find two indices"));
        assertTrue(explainAnswer.contains("exactly one answer"));
        assertTrue(explainAnswer.contains("[2,7], target 9 -> [0,1]"));
        assertTrue(explainAnswer.contains("class Solution { }"));
        assertFalse(explainAnswer.contains("What would you like to learn today?"));
    }

    @Test
    void everyExplicitActionPreservesMentorActionForProviderPrompt() throws Exception {
        set("groqEnabled", true);
        set("groqApiKey", "test-key-not-real");
        when(groq.chat(any(), anyList())).thenReturn(new GroqApiClient.Result("answer"));

        List<String> actions = List.of("hint", "debug", "optimize", "concept");
        for (String action : actions) {
            GeminiMentorRequest request = request("hi", true, true);
            request.setMentorAction(action);
            service.ask("student-all-actions", request);
        }

        org.mockito.ArgumentCaptor<String> promptCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(groq, org.mockito.Mockito.times(actions.size())).chat(promptCaptor.capture(), anyList());
        List<String> prompts = promptCaptor.getAllValues();
        for (int i = 0; i < actions.size(); i++) {
            assertTrue(prompts.get(i).contains("[Mentor action]\n" + actions.get(i)));
            assertTrue(prompts.get(i).contains("[Current user request]\nhi"));
            assertFalse(prompts.get(i).contains("What would you like to learn today?"));
        }
    }

    @Test
    void shareContextFalseDoesNotAppendProblemCodeOrResult() throws Exception {
        set("groqEnabled", true);
        set("groqApiKey", "test-key-not-real");
        when(groq.chat(any(), anyList())).thenReturn(new GroqApiClient.Result("answer"));
        GeminiMentorRequest request = request("hi", true, false); // short-circuit greeting; use concept for provider test
        request.setMessage("What is recursion?");
        request.setMentorAction("concept");
        GeminiMentorRequest.MentorContext context = new GeminiMentorRequest.MentorContext();
        context.setProblemTitle("PRIVATE PROBLEM");
        context.setSourceCode("PRIVATE CODE");
        request.setContext(context);
        request.setShareContext(false);

        service.ask("student-no-share", request);
        org.mockito.ArgumentCaptor<String> promptCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(groq).chat(promptCaptor.capture(), anyList());
        assertFalse(promptCaptor.getValue().contains("PRIVATE PROBLEM"));
        assertFalse(promptCaptor.getValue().contains("PRIVATE CODE"));
    }
}
