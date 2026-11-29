package com.srhcodeverse.backend.dto;

/**
 * Frontend-facing response. `source` honestly distinguishes a real Gemini
 * response from the local fallback, and `status` drives connection UI states.
 */
public class GeminiMentorResponse {

    private final String reply;
    private final String source;
    private final String status;
    private final String model;
    private final Integer totalTokens;

    public GeminiMentorResponse(String reply, String source, String status, String model, Integer totalTokens) {
        this.reply = reply;
        this.source = source;
        this.status = status;
        this.model = model;
        this.totalTokens = totalTokens;
    }

    public String getReply() { return reply; }
    public String getSource() { return source; }
    public String getStatus() { return status; }
    public String getModel() { return model; }
    public Integer getTotalTokens() { return totalTokens; }
}
