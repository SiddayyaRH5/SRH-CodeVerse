package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.exception.OtpException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Fail-closed mail sender used when no provider is configured. */
@Component
public class UnconfiguredOtpEmailSender implements OtpEmailSender {

    @Override
    public void sendOtp(String toEmail, String purpose, String otp, int expiryMinutes) {
        throw new OtpException(OtpException.Kind.CONFIGURATION, HttpStatus.SERVICE_UNAVAILABLE,
                "Email verification is not configured on this server.");
    }
}
