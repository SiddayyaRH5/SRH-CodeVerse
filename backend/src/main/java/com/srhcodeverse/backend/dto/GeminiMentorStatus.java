package com.srhcodeverse.backend.dto;

/** Safe, non-secret configuration status for the authenticated mentor UI. */
public class GeminiMentorStatus {

    private final boolean configured;
    private final boolean enabled;
    private final boolean keyPresent;
    private final boolean freeTierOnly;
    private final String model;
    private final String reason;

    public GeminiMentorStatus(boolean configured, boolean enabled, boolean keyPresent,
                              boolean freeTierOnly, String model, String reason) {
        this.configured = configured;
        this.enabled = enabled;
        this.keyPresent = keyPresent;
        this.freeTierOnly = freeTierOnly;
        this.model = model;
        this.reason = reason;
    }

    public boolean isConfigured() { return configured; }
    public boolean isEnabled() { return enabled; }
    public boolean isKeyPresent() { return keyPresent; }
    public boolean isFreeTierOnly() { return freeTierOnly; }
    public String getModel() { return model; }
    public String getReason() { return reason; }
}
