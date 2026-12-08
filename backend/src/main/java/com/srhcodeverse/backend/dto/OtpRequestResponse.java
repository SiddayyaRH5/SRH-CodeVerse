package com.srhcodeverse.backend.dto;

/** Safe response for OTP send/resend/recovery initiation. Never includes a code. */
public class OtpRequestResponse {

    private final String message;
    private final int expiresInSeconds;

    public OtpRequestResponse(String message, int expiresInSeconds) {
        this.message = message;
        this.expiresInSeconds = expiresInSeconds;
    }

    public String getMessage() { return message; }
    public int getExpiresInSeconds() { return expiresInSeconds; }
}
