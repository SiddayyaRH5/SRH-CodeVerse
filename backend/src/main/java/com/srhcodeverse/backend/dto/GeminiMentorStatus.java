package com.srhcodeverse.backend.dto;

/** Safe, non-secret configuration status for the authenticated mentor UI. */
public class GeminiMentorStatus {

    private final boolean configured;
    private final boolean enabled;
    private final boolean keyPresent;
    private final boolean freeTierOnly;
    private final String model;
    private final String reason;
    private final String provider;
    private final boolean groqConfigured;
    private final boolean geminiConfigured;
    private final String fallbackMode;

    public GeminiMentorStatus(boolean configured, boolean enabled, boolean keyPresent,
                              boolean freeTierOnly, String model, String reason) {
        this(configured, enabled, keyPresent, freeTierOnly, model, reason, "groq", false, false, "faq");
    }

    public GeminiMentorStatus(boolean configured, boolean enabled, boolean keyPresent,
                              boolean freeTierOnly, String model, String reason, String provider,
                              boolean groqConfigured, boolean geminiConfigured, String fallbackMode) {
        this.configured = configured;
        this.enabled = enabled;
        this.keyPresent = keyPresent;
        this.freeTierOnly = freeTierOnly;
        this.model = model;
        this.reason = reason;
        this.provider = provider;
        this.groqConfigured = groqConfigured;
        this.geminiConfigured = geminiConfigured;
        this.fallbackMode = fallbackMode;
    }

    public boolean isConfigured() { return configured; }
    public boolean isEnabled() { return enabled; }
    public boolean isKeyPresent() { return keyPresent; }
    public boolean isFreeTierOnly() { return freeTierOnly; }
    public String getModel() { return model; }
    public String getReason() { return reason; }
    public String getProvider() { return provider; }
    public boolean isGroqConfigured() { return groqConfigured; }
    public boolean isGeminiConfigured() { return geminiConfigured; }
    public String getFallbackMode() { return fallbackMode; }
}
