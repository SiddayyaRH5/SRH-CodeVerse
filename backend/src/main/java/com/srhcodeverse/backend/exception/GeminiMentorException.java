package com.srhcodeverse.backend.exception;

import org.springframework.http.HttpStatus;

/** Sanitized provider/configuration failure. Never carries raw provider text. */
public class GeminiMentorException extends RuntimeException {

    public enum Kind {
        CONFIGURATION,
        QUOTA,
        PROVIDER,
        TIMEOUT,
        INVALID_REQUEST
    }

    private final Kind kind;
    private final HttpStatus httpStatus;
    private final String publicMessage;

    public GeminiMentorException(Kind kind, HttpStatus httpStatus, String publicMessage) {
        super(publicMessage);
        this.kind = kind;
        this.httpStatus = httpStatus;
        this.publicMessage = publicMessage;
    }

    public Kind getKind() { return kind; }
    public HttpStatus getHttpStatus() { return httpStatus; }
    public String getPublicMessage() { return publicMessage; }
}
