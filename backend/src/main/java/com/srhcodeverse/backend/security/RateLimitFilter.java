package com.srhcodeverse.backend.security;

import com.srhcodeverse.backend.service.RateLimitService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

/**
 * Applies stricter rate limits to authentication, OTP/recovery, and costly
 * code-execution endpoints. Returns HTTP 429 with {@code Retry-After}.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Duration ONE_MINUTE = Duration.ofMinutes(1);

    private final RateLimitService rateLimitService;
    private final boolean enabled;
    private final boolean trustProxyHeaders;
    private final int loginPerMinute;
    private final int registerPerMinute;
    private final int otpPerMinute;
    private final int executePerMinute;

    public RateLimitFilter(
            RateLimitService rateLimitService,
            @Value("${codeverse.rate-limit.enabled:true}") boolean enabled,
            @Value("${codeverse.rate-limit.trust-proxy-headers:false}") boolean trustProxyHeaders,
            @Value("${codeverse.rate-limit.login-per-minute:10}") int loginPerMinute,
            @Value("${codeverse.rate-limit.register-per-minute:5}") int registerPerMinute,
            @Value("${codeverse.rate-limit.otp-per-minute:5}") int otpPerMinute,
            @Value("${codeverse.rate-limit.execute-per-minute:20}") int executePerMinute) {
        this.rateLimitService = rateLimitService;
        this.enabled = enabled;
        this.trustProxyHeaders = trustProxyHeaders;
        this.loginPerMinute = loginPerMinute;
        this.registerPerMinute = registerPerMinute;
        this.otpPerMinute = otpPerMinute;
        this.executePerMinute = executePerMinute;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (!enabled || !"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        LimitPolicy policy = resolvePolicy(path);
        if (policy == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = policy.perUser ? resolveUserOrIp(request) : resolveClientIp(request);
        RateLimitService.RateLimitResult result = rateLimitService.check(policy.bucket, key, policy.limit, ONE_MINUTE);
        if (!result.allowed()) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(result.retryAfterSeconds()));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"message\":\"Too many requests. Please try again later.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private LimitPolicy resolvePolicy(String path) {
        if (path == null) {
            return null;
        }
        if (path.equals("/api/auth/login")) {
            return new LimitPolicy("auth-login", loginPerMinute, false);
        }
        if (path.equals("/api/auth/register")) {
            return new LimitPolicy("auth-register", registerPerMinute, false);
        }
        if (path.startsWith("/api/auth/otp/")
                || path.startsWith("/api/auth/recovery/")
                || path.startsWith("/api/auth/forgot-password")
                || path.startsWith("/api/auth/password-reset")) {
            return new LimitPolicy("auth-otp", otpPerMinute, false);
        }
        if (path.equals("/api/auth/oauth/exchange-code")
                || path.equals("/api/auth/trainer-invitations/accept")) {
            return new LimitPolicy("auth-login", loginPerMinute, false);
        }
        if (path.matches("^/api/problems/[^/]+/(run|submit)$")) {
            return new LimitPolicy("code-exec", executePerMinute, true);
        }
        return null;
    }

    private String resolveUserOrIp(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !"anonymousUser".equals(auth.getName())) {
            return "u:" + auth.getName();
        }
        return "ip:" + resolveClientIp(request);
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (trustProxyHeaders) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                // Take the rightmost hop appended by the trusted proxy to limit spoofing.
                String[] parts = forwarded.split(",");
                String candidate = parts[parts.length - 1].trim();
                if (!candidate.isEmpty()) {
                    return candidate;
                }
            }
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    private record LimitPolicy(String bucket, int limit, boolean perUser) {
    }
}
