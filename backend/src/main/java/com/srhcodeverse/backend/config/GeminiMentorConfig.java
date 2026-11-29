package com.srhcodeverse.backend.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Runtime configuration for the optional Gemini mentor integration.
 * Fail-closed: disabled unless explicitly enabled and a key is present.
 */
@Component
public class GeminiMentorConfig {

    private static final Logger log = LoggerFactory.getLogger(GeminiMentorConfig.class);

    @Value("${gemini.api.key:}")
    private String apiKey;

    @Value("${gemini.model:gemini-3.8-flash}")
    private String model;

    @Value("${gemini.enabled:false}")
    private boolean enabled;

    @Value("${gemini.free-tier-only:true}")
    private boolean freeTierOnly;

    @Value("${gemini.connect-timeout-ms:3000}")
    private int connectTimeoutMs;

    @Value("${gemini.response-timeout-ms:20000}")
    private int responseTimeoutMs;

    @Value("${gemini.max-output-tokens:700}")
    private int maxOutputTokens;

    @Value("${gemini.max-message-chars:2000}")
    private int maxMessageChars;

    @Value("${gemini.max-history-turns:8}")
    private int maxHistoryTurns;

    @Value("${gemini.max-history-chars:8000}")
    private int maxHistoryChars;

    @Value("${gemini.max-context-chars:6000}")
    private int maxContextChars;

    @Value("${gemini.per-user-per-minute:5}")
    private int perUserPerMinute;

    @Value("${gemini.global-per-minute:30}")
    private int globalPerMinute;

    @Value("${groq.enabled:false}")
    private boolean groqEnabled;

    @Value("${groq.api.key:}")
    private String groqApiKey;

    @Value("${groq.model:openai/gpt-oss-20b}")
    private String groqModel;

    @Value("${ai.provider:groq}")
    private String aiProvider;

    @Value("${ai.fallback-mode:faq}")
    private String aiFallbackMode;

    @Value("${ai.connect-timeout-ms:3000}")
    private int aiConnectTimeoutMs;

    @Value("${ai.response-timeout-ms:20000}")
    private int aiResponseTimeoutMs;

    private boolean hasRealKey() {
        if (apiKey == null || apiKey.isBlank()) return false;
        String trimmed = apiKey.trim();
        return !trimmed.toUpperCase().startsWith("REPLACE_WITH")
                && !trimmed.toUpperCase().startsWith("YOUR_");
    }

    public boolean isConfigured() {
        return enabled && hasRealKey() && modelIsValid() && freeTierOnly;
    }

    private boolean modelIsValid() {
        String value = model();
        return value.matches("[a-z0-9][a-z0-9._-]{2,60}");
    }

    /** Non-sensitive internal reason used by diagnostics and error messages. */
    public String statusReason() {
        if (!enabled) return "gemini_disabled";
        if (!hasRealKey()) return "api_key_missing";
        if (!modelIsValid() || !freeTierOnly) return "invalid_configuration";
        return "configured";
    }

    public String apiKey() {
        return apiKey == null ? "" : apiKey.trim();
    }

    /** True only for a non-placeholder key value; never returns the value. */
    public boolean hasApiKey() {
        return hasRealKey();
    }

    @PostConstruct
    void logSafeStatus() {
        log.info("Gemini mentor status: configured={}, enabled={}, keyPresent={}, freeTierOnly={}, model={}, reason={}",
                isConfigured(), enabled, hasRealKey(), freeTierOnly, model(), statusReason());
    }

    public String model() {
        return model == null || model.isBlank() ? "gemini-3.8-flash" : model.trim();
    }

    public boolean isEnabled() { return enabled; }
    public boolean isFreeTierOnly() { return freeTierOnly; }
    public int connectTimeoutMs() { return Math.max(500, connectTimeoutMs); }
    public int responseTimeoutMs() { return Math.max(1000, responseTimeoutMs); }
    public int maxOutputTokens() { return Math.max(100, Math.min(2048, maxOutputTokens)); }
    public int maxMessageChars() { return Math.max(1, maxMessageChars); }
    public int maxHistoryTurns() { return Math.max(0, Math.min(20, maxHistoryTurns)); }
    public int maxHistoryChars() { return Math.max(0, maxHistoryChars); }
    public int maxContextChars() { return Math.max(0, maxContextChars); }
    public int perUserPerMinute() { return Math.max(1, perUserPerMinute); }
    public int globalPerMinute() { return Math.max(1, globalPerMinute); }

    public boolean isGroqEnabled() { return groqEnabled; }
    public boolean hasGroqKey() {
        return groqApiKey != null && !groqApiKey.isBlank()
                && !groqApiKey.trim().toUpperCase().startsWith("REPLACE_WITH");
    }
    public String groqKey() { return groqApiKey == null ? "" : groqApiKey.trim(); }
    public String groqModel() {
        return groqModel == null || groqModel.isBlank() ? "openai/gpt-oss-20b" : groqModel.trim();
    }
    public String aiProvider() {
        String value = aiProvider == null ? "groq" : aiProvider.trim().toLowerCase();
        return value.isEmpty() ? "groq" : value;
    }
    public String aiFallbackMode() {
        String value = aiFallbackMode == null ? "faq" : aiFallbackMode.trim().toLowerCase();
        return value.isEmpty() ? "faq" : value;
    }
    public int aiConnectTimeoutMs() { return Math.max(500, aiConnectTimeoutMs); }
    public int aiResponseTimeoutMs() { return Math.max(1000, aiResponseTimeoutMs); }
}
