package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.GeminiMentorConfig;
import com.srhcodeverse.backend.dto.GeminiMentorRequest;
import com.srhcodeverse.backend.dto.MentorAnswer;
import com.srhcodeverse.backend.exception.GeminiMentorException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unified mentor: live provider when configured and consented, otherwise a
 * curated built-in FAQ. Provider answers are never mixed with built-in text.
 */
@Service
public class HybridMentorService {

    private final GeminiMentorConfig config;
    private final GroqApiClient groqClient;
    private final GeminiApiClient geminiClient;
    private final MentorFaqService faq;
    private final Map<String, Deque<Instant>> perUser = new ConcurrentHashMap<>();
    private final Deque<Instant> global = new ArrayDeque<>();

    public HybridMentorService(GeminiMentorConfig config, GroqApiClient groqClient,
                               GeminiApiClient geminiClient, MentorFaqService faq) {
        this.config = config;
        this.groqClient = groqClient;
        this.geminiClient = geminiClient;
        this.faq = faq;
    }

    public MentorAnswer ask(String username, GeminiMentorRequest request) {
        String message = request == null || request.getMessage() == null
                ? "" : request.getMessage().trim();
        if (message.isEmpty()) {
            throw new GeminiMentorException(GeminiMentorException.Kind.INVALID_REQUEST,
                    HttpStatus.BAD_REQUEST, "Message must not be blank.");
        }
        if (message.length() > config.maxMessageChars()) {
            throw new GeminiMentorException(GeminiMentorException.Kind.INVALID_REQUEST,
                    HttpStatus.BAD_REQUEST, "Message is too long.");
        }
        checkRateLimits(username == null ? "anonymous" : username);

        String provider = config.aiProvider();
        boolean liveAvailable = request.isConsentAccepted()
                && ("groq".equals(provider) && config.isGroqEnabled() && config.hasGroqKey()
                    || "gemini".equals(provider) && config.isConfigured());

        if (liveAvailable) {
            try {
                if ("gemini".equals(provider)) {
                    GeminiApiClient.Result result = geminiClient.chat(message, trimmedHistory(request.getHistory()));
                    return new MentorAnswer(result.text(), "gemini", "Gemini · live AI", "General",
                            config.model(), faq.suggestions(""), "");
                }
                GroqApiClient.Result result = groqClient.chat(message, groqHistory(request.getHistory()));
                return new MentorAnswer(result.text(), "groq", "Groq · live AI", "General",
                        config.groqModel(), faq.suggestions(""), "");
            } catch (GeminiMentorException providerError) {
                if (!"faq".equals(config.aiFallbackMode())) throw providerError;
                MentorAnswer fallback = builtIn(message);
                return new MentorAnswer(fallback.getAnswer(), fallback.getSource(), fallback.getLabel(),
                        fallback.getCategory(), null, fallback.getSuggestions(),
                        "Live AI is unavailable: " + providerError.getPublicMessage()
                                + " Showing a built-in answer instead.");
            }
        }
        return builtIn(message);
    }

    private MentorAnswer builtIn(String message) {
        MentorFaqService.Match match = faq.find(message);
        if (match == null) {
            return new MentorAnswer(
                    "I don't have a built-in answer for that question, and live AI is not connected. "
                            + "Try one of the suggested questions below, or enable a free-tier provider with your consent.",
                    "faq", "Built-in answer", "General", null,
                    faq.suggestions(""), "");
        }
        return new MentorAnswer(match.answer(), "faq", "Built-in answer", match.category(),
                null, faq.suggestions(match.category()), "");
    }

    private List<GeminiMentorRequest.Turn> trimmedHistory(List<GeminiMentorRequest.Turn> history) {
        List<GeminiMentorRequest.Turn> result = new ArrayList<>();
        if (history == null) return result;
        int from = Math.max(0, history.size() - config.maxHistoryTurns());
        int chars = 0;
        for (int i = from; i < history.size(); i++) {
            GeminiMentorRequest.Turn turn = history.get(i);
            if (turn == null || turn.getContent() == null) continue;
            if (chars + turn.getContent().length() > config.maxHistoryChars()) break;
            chars += turn.getContent().length();
            result.add(turn);
        }
        return result;
    }

    private List<Map<String, String>> groqHistory(List<GeminiMentorRequest.Turn> history) {
        List<Map<String, String>> result = new ArrayList<>();
        for (GeminiMentorRequest.Turn turn : trimmedHistory(history)) {
            String role = turn.getRole() == null ? "" : turn.getRole().toLowerCase(Locale.ROOT);
            if (!"user".equals(role) && !"mentor".equals(role) && !"assistant".equals(role)) continue;
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("role", "user".equals(role) ? "user" : "assistant");
            entry.put("content", turn.getContent());
            result.add(entry);
        }
        return result;
    }

    private void checkRateLimits(String username) {
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(60);
        synchronized (global) {
            prune(global, cutoff);
            if (global.size() >= config.globalPerMinute()) throw rateLimited();
            global.add(now);
        }
        Deque<Instant> window = perUser.computeIfAbsent(username, key -> new ArrayDeque<>());
        synchronized (window) {
            prune(window, cutoff);
            if (window.size() >= config.perUserPerMinute()) throw rateLimited();
            window.add(now);
        }
    }

    private void prune(Deque<Instant> window, Instant cutoff) {
        while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) window.pollFirst();
    }

    private GeminiMentorException rateLimited() {
        return new GeminiMentorException(GeminiMentorException.Kind.QUOTA,
                HttpStatus.TOO_MANY_REQUESTS, "Too many mentor requests. Local guidance is still available.");
    }
}
