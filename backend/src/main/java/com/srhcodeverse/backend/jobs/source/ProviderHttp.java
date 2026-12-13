package com.srhcodeverse.backend.jobs.source;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/**
 * Shared outbound HTTP for public job-board APIs: no redirects, host validation,
 * size/time limits, retry with backoff and Retry-After support (429/5xx).
 */
final class ProviderHttp {

    private static final int MAX_BYTES = 4_000_000;
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private ProviderHttp() {
    }

    static String get(String url, Set<String> allowedHosts) throws JobSource.JobSourceException {
        URI uri = URI.create(url);
        HostSafety.assertSafe(uri, allowedHosts);
        Exception last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(20))
                        .header("Accept", "application/json")
                        .header("User-Agent", "SRH-CodeVerse-JobDiscovery/1.0")
                        .GET()
                        .build();
                HttpResponse<byte[]> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray());
                int code = response.statusCode();
                if (code == 429 || code >= 500) {
                    long waitMs = retryAfterMillis(response).orElse(250L * attempt);
                    sleep(Math.min(waitMs, 5_000L));
                    last = new JobSource.JobSourceException("HTTP " + code + " from " + uri.getHost());
                    continue;
                }
                if (code < 200 || code >= 300) {
                    throw new JobSource.JobSourceException("HTTP " + code + " from " + uri.getHost());
                }
                if (response.body().length > MAX_BYTES) {
                    throw new JobSource.JobSourceException("Response too large from " + uri.getHost());
                }
                return new String(response.body(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (JobSource.JobSourceException ex) {
                throw ex;
            } catch (Exception ex) {
                last = ex;
                sleep(250L * attempt);
            }
        }
        throw new JobSource.JobSourceException("Could not fetch " + uri.getHost()
                + (last == null ? "" : ": " + last.getMessage()));
    }

    private static java.util.Optional<Long> retryAfterMillis(HttpResponse<?> response) {
        return response.headers().firstValue("Retry-After").flatMap(value -> {
            try {
                return java.util.Optional.of(Long.parseLong(value.trim()) * 1000L);
            } catch (NumberFormatException ex) {
                return java.util.Optional.empty();
            }
        });
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    /** Senior/management roles are out of scope for this fresher-focused portal. */
    static boolean isSeniorTitle(String title) {
        if (title == null) return true;
        String normalized = title.toLowerCase(Locale.ROOT);
        for (String marker : new String[]{"senior", "sr.", "lead", "principal", "staff", "manager",
                "director", "architect", "head of", "vp ", "vice president", "distinguished"}) {
            if (normalized.contains(marker)) return true;
        }
        return false;
    }

    /** Normalizes provider employment labels onto the existing EmploymentType values. */
    static String employmentType(String providerValue, String title) {
        String value = ((providerValue == null ? "" : providerValue) + " " + (title == null ? "" : title))
                .toLowerCase(Locale.ROOT);
        if (value.contains("intern")) return "INTERNSHIP";
        if (value.contains("part")) return "PART_TIME";
        if (value.contains("contract") || value.contains("temporary")) return "CONTRACT";
        return "FULL_TIME";
    }

    static String stripHtml(String html) {
        if (html == null) return null;
        String decoded = html.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
                .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'");
        return decoded.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                .replaceAll("(?s)<[^>]+>", " ")
                .replaceAll("\\s+", " ").trim();
    }
}
