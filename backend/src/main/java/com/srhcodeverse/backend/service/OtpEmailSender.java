package com.srhcodeverse.backend.service;

/** Email transport abstraction. Implementations receive the OTP only to send it, never to log it. */
public interface OtpEmailSender {

    void sendOtp(String toEmail, String purpose, String otp, int expiryMinutes);
}
