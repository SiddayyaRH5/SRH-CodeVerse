package com.srhcodeverse.backend.service;

import java.net.URI;
import java.util.Locale;

/**
 * Validates lesson video and thumbnail URLs to block unsafe schemes and
 * loopback/private metadata hosts, while identifying supported video providers.
 */
public final class VideoUrlValidator {

    private VideoUrlValidator() {}

    public record ValidatedVideo(String url, String provider) {}

    /** Returns the provider label for a safe video URL. */
    public static String detectProvider(String rawUrl) {
        return validateVideoUrl(rawUrl).provider();
    }

    public static ValidatedVideo validateVideoUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return new ValidatedVideo(null, null);
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > 1000) {
            throw new IllegalArgumentException("Video URL must be at most 1000 characters");
        }
        URI uri = parseSafeUri(trimmed, "Video URL");
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        String provider;
        if (matchesHost(host, "youtube.com") || matchesHost(host, "youtu.be") || matchesHost(host, "youtube-nocookie.com")) {
            provider = "YOUTUBE";
        } else if (matchesHost(host, "vimeo.com")) {
            provider = "VIMEO";
        } else {
            provider = "DIRECT";
        }
        return new ValidatedVideo(trimmed, provider);
    }

    public static String validateOptionalHttpUrl(String rawUrl, String fieldLabel) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return null;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.startsWith("/") && !trimmed.startsWith("//")) {
            return trimmed;
        }
        if (trimmed.length() > 1000) {
            throw new IllegalArgumentException(fieldLabel + " must be at most 1000 characters");
        }
        parseSafeUri(trimmed, fieldLabel);
        return trimmed;
    }

    private static boolean matchesHost(String host, String allowedDomain) {
        return host.equals(allowedDomain) || host.endsWith("." + allowedDomain);
    }

    private static URI parseSafeUri(String rawUrl, String fieldLabel) {
        URI uri;
        try {
            uri = URI.create(rawUrl);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(fieldLabel + " is not a valid URL");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            throw new IllegalArgumentException(fieldLabel + " must start with https:// or http://");
        }
        if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " must not contain embedded credentials");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " must include a valid host");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (lowerHost.startsWith("[") && lowerHost.endsWith("]")) {
            lowerHost = lowerHost.substring(1, lowerHost.length() - 1);
        }
        if (lowerHost.equals("localhost")
                || lowerHost.endsWith(".localhost")
                || lowerHost.equals("127.0.0.1")
                || lowerHost.startsWith("127.")
                || lowerHost.equals("0.0.0.0")
                || lowerHost.equals("169.254.169.254")
                || lowerHost.startsWith("169.254.")
                || lowerHost.startsWith("10.")
                || lowerHost.startsWith("192.168.")
                || lowerHost.matches("^172\\.(1[6-9]|2\\d|3[0-1])\\..*")
                || lowerHost.equals("::1")
                || lowerHost.equals("0:0:0:0:0:0:0:1")
                || lowerHost.startsWith("fc")
                || lowerHost.startsWith("fd")
                || lowerHost.startsWith("fe80:")) {
            throw new IllegalArgumentException(fieldLabel + " cannot point to a private or local network address");
        }
        return uri;
    }
}
