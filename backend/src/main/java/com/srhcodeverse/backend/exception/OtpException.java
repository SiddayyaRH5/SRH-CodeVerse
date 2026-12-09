package com.srhcodeverse.backend.exception;

import org.springframework.http.HttpStatus;

/** Sanitized OTP/account verification failure. Never carries OTP values or email content. */
public class OtpException extends RuntimeException {

    public enum Kind {
        CONFIGURATION,
        INVALID_REQUEST,
        INVALID_OTP,
        EXPIRED,
        CONSUMED,
        RATE_LIMITED,
        DELIVERY,
        CONFLICT
    }

    private final Kind kind;
    private final HttpStatus status;
    private final String publicMessage;

    public OtpException(Kind kind, HttpStatus status, String publicMessage) {
        super(publicMessage);
        this.kind = kind;
        this.status = status;
        this.publicMessage = publicMessage;
    }

    public Kind getKind() { return kind; }
    public HttpStatus getStatus() { return status; }
    public String getPublicMessage() { return publicMessage; }
}
