package com.srhcodeverse.backend.jobs.source;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.source.JobSource.DiscoveredJob;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads configured public company job feeds (JSON). Only operator-configured URLs
 * are fetched, never a URL supplied by a request, so this cannot be used for SSRF.
 *
 * Feed schema (array, or {"jobs":[...]}):
 * [{ "title","company","location","employmentType","workArrangement","experience",
 *    "experienceYears","description","applyUrl","sourceUrl","externalId",
 *    "salaryMin","salaryMax","currency","postedAt","deadline","skills" }]
 *
 * Configuration: job.ingestion.feed-urls (comma separated), job.ingestion.feed-token (optional bearer).
 */
@Component
public class JsonFeedJobSource implements JobSource {

    private static final int MAX_BYTES = 2_000_000;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Value("${job.ingestion.feed-urls:}")
    private String feedUrls;

    @Value("${job.ingestion.feed-token:}")
    private String feedToken;

    @Value("${job.ingestion.allowed-feed-hosts:}")
    private String allowedFeedHosts;

    private volatile List<String> verifiedUrls = List.of();
    private volatile long verifiedAt = 0L;
    private static final long VERIFY_CACHE_MS = 5 * 60 * 1000L;

    public JsonFeedJobSource(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "json-feed";
    }

    @Override
    public List<DiscoveredJob> fetch(int limit) throws JobSourceException {
        List<DiscoveredJob> jobs = new ArrayList<>();
        if (feedUrls == null || feedUrls.isBlank()) {
            return jobs;
        }
        for (String rawUrl : feedUrls.split(",")) {
            String url = rawUrl.trim();
            if (url.isEmpty() || jobs.size() >= limit) continue;
            try {
                jobs.addAll(fetchFeed(url, limit - jobs.size()));
            } catch (JobSourceException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new JobSourceException("Could not read feed " + url + ": " + ex.getMessage(), ex);
            }
        }
        return jobs;
    }

    private List<DiscoveredJob> fetchFeed(String url, int limit) throws Exception {
        URI uri = URI.create(url);
        HostSafety.assertSafe(uri, allowedHosts());
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .GET();
        if (feedToken != null && !feedToken.isBlank()) {
            builder.header("Authorization", "Bearer " + feedToken);
        }
        HttpResponse<byte[]> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new JobSourceException("Feed " + url + " returned HTTP " + response.statusCode());
        }
        if (response.body().length > MAX_BYTES) {
            throw new JobSourceException("Feed " + url + " is too large");
        }
        JsonNode root = objectMapper.readTree(response.body());
        JsonNode items = root.isArray() ? root : root.path("jobs");
        List<DiscoveredJob> jobs = new ArrayList<>();
        for (JsonNode node : items) {
            if (jobs.size() >= limit) break;
            jobs.add(parse(node));
        }
        return jobs;
    }

    private DiscoveredJob parse(JsonNode node) {        return new DiscoveredJob(
                text(node, "title"), text(node, "company"), text(node, "location"),
                text(node, "employmentType"), text(node, "workArrangement"),
                text(node, "experience"), intOrNull(node, "experienceYears"),
                text(node, "description"), text(node, "applyUrl"), text(node, "sourceUrl"),
                text(node, "externalId"), decimalOrNull(node, "salaryMin"),
                decimalOrNull(node, "salaryMax"), text(node, "currency"),
                dateOrNull(node, "postedAt"), dateOrNull(node, "deadline"), text(node, "skills"));
    }

    /**
     * Re-checks the configured feeds: a URL still present is OPEN, a URL absent
     * from a successfully fetched non-empty feed is CLOSED. Errors are UNAVAILABLE
     * so a network failure never expires a valid posting.
     */
    @Override
    public Verification verify(JobPosting job) {
        if (job.getSourceName() == null || !job.getSourceName().equals(name()) || job.getCanonicalUrl() == null) {
            return Verification.UNKNOWN;
        }
        try {
            List<String> urls = verifiedFeedUrls();
            if (urls.isEmpty()) return Verification.UNKNOWN;
            String target = originAndPath(job.getCanonicalUrl());
            return urls.stream().map(this::originAndPath).anyMatch(target::equals)
                    ? Verification.OPEN : Verification.CLOSED;
        } catch (Exception ex) {
            return Verification.UNAVAILABLE;
        }
    }

    private List<String> verifiedFeedUrls() throws JobSourceException {
        long now = System.currentTimeMillis();
        List<String> cached = verifiedUrls;
        if (!cached.isEmpty() && now - verifiedAt < VERIFY_CACHE_MS) return cached;
        List<String> urls = fetch(500).stream().map(DiscoveredJob::applyUrl)
                .filter(Objects::nonNull).toList();
        verifiedUrls = urls;
        verifiedAt = now;
        return urls;
    }

    private String originAndPath(String url) {
        try {
            URI uri = URI.create(url.trim());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath() == null ? "" : uri.getPath().replaceAll("/+$", "");
            return host + path;
        } catch (Exception ex) {
            return "";
        }
    }

    private Set<String> allowedHosts() {
        if (allowedFeedHosts == null || allowedFeedHosts.isBlank()) return Set.of();
        return Arrays.stream(allowedFeedHosts.split(","))
                .map(String::trim).map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toSet());
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static Integer intOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || !value.isNumber() ? null : value.asInt();
    }

    private static BigDecimal decimalOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || !value.isNumber() ? null : value.decimalValue();
    }

    private static LocalDateTime dateOrNull(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDateTime.parse(value.trim());
        } catch (Exception ex) {
            return null;
        }
    }
}
