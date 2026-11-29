package com.srhcodeverse.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Runtime configuration for the optional Gemini mentor integration.
 * Fail-closed: disabled unless explicitly enabled and a key is present.
 */
@Component
public class GeminiMentorConfig {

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

    public boolean isConfigured() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }

    public String apiKey() {
        return apiKey == null ? "" : apiKey.trim();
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
}
