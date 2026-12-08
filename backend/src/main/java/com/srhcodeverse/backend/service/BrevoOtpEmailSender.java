package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.OtpProperties;
import com.srhcodeverse.backend.exception.OtpException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Free-tier-first Brevo SMTP/REST delivery. Credentials come only from environment-backed properties. */
@Component
@Primary
@ConditionalOnProperty(prefix = "brevo", name = "api-key")
public class BrevoOtpEmailSender implements OtpEmailSender {

    private final OtpProperties otpProperties;
    private final String fromEmail;
    private final String fromName;
    private final RestClient restClient;

    public BrevoOtpEmailSender(OtpProperties otpProperties,
                               @Value("${brevo.api-key:}") String apiKey,
                               @Value("${mail.from-email:}") String fromEmail,
                               @Value("${mail.from-name:SRH CodeVerse}") String fromName) {
        this.otpProperties = otpProperties;
        this.fromEmail = fromEmail;
        this.fromName = fromName;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder()
                .baseUrl("https://api.brevo.com/v3/smtp/email")
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("api-key", apiKey.trim())
                .build();
    }

    @Override
    public void sendOtp(String toEmail, String purpose, String otp, int expiryMinutes) {
        if (fromEmail == null || fromEmail.isBlank()) {
            throw new OtpException(OtpException.Kind.CONFIGURATION,
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Email verification is not configured on this server.");
        }
        boolean registration = "REGISTRATION".equals(purpose);
        String subject = registration
                ? "Verify your " + otpProperties.getAppName() + " account"
                : "Reset your " + otpProperties.getAppName() + " password";
        String action = registration ? "complete your registration" : "reset your password";
        String text = "Your one-time code is " + otp + ".\n\n"
                + "Use it to " + action + ". The code expires in " + expiryMinutes + " minutes.\n"
                + "If you did not request this, you can ignore this email.";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sender", Map.of("name", fromName, "email", fromEmail));
        payload.put("to", List.of(Map.of("email", toEmail)));
        payload.put("subject", subject);
        payload.put("textContent", text);
        try {
            restClient.post().body(payload).retrieve().toBodilessEntity();
        } catch (RestClientResponseException | ResourceAccessException ex) {
            // Never log provider body, headers, OTP or recipient address.
            throw new OtpException(OtpException.Kind.DELIVERY,
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "We could not send the verification email. Please try again shortly.");
        }
    }
}
