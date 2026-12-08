package com.srhcodeverse.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Non-secret OTP policy settings. The HMAC secret is injected separately. */
@Component
@ConfigurationProperties(prefix = "otp")
public class OtpProperties {

    private boolean enabled = false;
    private int length = 6;
    private int expirySeconds = 300;
    private int maxAttempts = 5;
    private int resendCooldownSeconds = 60;
    private int maxSendsPerHour = 5;
    private String appName = "SRH CodeVerse";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public int getLength() { return length; }
    public void setLength(int length) { this.length = length; }

    public int getExpirySeconds() { return expirySeconds; }
    public void setExpirySeconds(int expirySeconds) { this.expirySeconds = expirySeconds; }

    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }

    public int getResendCooldownSeconds() { return resendCooldownSeconds; }
    public void setResendCooldownSeconds(int resendCooldownSeconds) { this.resendCooldownSeconds = resendCooldownSeconds; }

    public int getMaxSendsPerHour() { return maxSendsPerHour; }
    public void setMaxSendsPerHour(int maxSendsPerHour) { this.maxSendsPerHour = maxSendsPerHour; }

    public String getAppName() { return appName; }
    public void setAppName(String appName) { this.appName = appName; }
}
