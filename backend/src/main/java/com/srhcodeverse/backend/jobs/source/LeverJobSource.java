package com.srhcodeverse.backend.jobs.source;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lever public postings API. https://github.com/lever/postings-api
 *
 * Boards are configured as {@code slug:Company Name} pairs in
 * JOB_INGESTION_LEVER_BOARDS. The API host can be switched to the EU endpoint
 * with JOB_INGESTION_LEVER_API_BASE (https://api.eu.lever.co).
 */
@Component
public class LeverJobSource implements JobSource {

    private static final Set<String> ALLOWED_HOSTS = Set.of("api.lever.co", "api.eu.lever.co");

    private final ObjectMapper objectMapper;

    @Value("${job.ingestion.lever-boards:}")
    private String boards;

    @Value("${job.ingestion.lever-api-base:https://api.lever.co}")
    private String apiBase;

    public LeverJobSource(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "lever";
    }

    @Override
    public List<DiscoveredJob> fetch(int limit) throws JobSourceException {
        List<DiscoveredJob> jobs = new ArrayList<>();
        for (Map.Entry<String, String> board : boards().entrySet()) {
            if (jobs.size() >= limit) break;
            try {
                String body = ProviderHttp.get(apiBase.replaceAll("/+$", "") + "/v0/postings/"
                        + board.getKey() + "?mode=json", ALLOWED_HOSTS);
                jobs.addAll(parse(objectMapper.readTree(body), board.getValue()));
            } catch (JobSourceException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new JobSourceException("Invalid Lever response for " + board.getKey() + ": " + ex.getMessage(), ex);
            }
        }
        return jobs.size() > limit ? jobs.subList(0, limit) : jobs;
    }

    List<DiscoveredJob> parse(JsonNode root, String company) {
        List<DiscoveredJob> jobs = new ArrayList<>();
        if (!root.isArray()) return jobs;
        for (JsonNode node : root) {
            String title = text(node, "text");
            if (title == null || ProviderHttp.isSeniorTitle(title)) continue;
            JsonNode categories = node.path("categories");
            String url = text(node, "hostedUrl");
            if (url == null) url = text(node, "applyUrl");
            Long created = node.hasNonNull("createdAt") ? node.get("createdAt").asLong() : null;
            LocalDateTime postedAt = created == null ? null
                    : LocalDateTime.ofInstant(Instant.ofEpochMilli(created), ZoneOffset.UTC);
            String description = text(node, "descriptionPlain");
            if (description == null) description = ProviderHttp.stripHtml(text(node, "description"));
            jobs.add(new DiscoveredJob(
                    title, company, categories.path("location").asText(null),
                    ProviderHttp.employmentType(categories.path("commitment").asText(null), title), null,
                    null, null, description, url, url, text(node, "id"),
                    null, null, null, postedAt, null, categories.path("team").asText(null)));
        }
        return jobs;
    }

    private Map<String, String> boards() {
        Map<String, String> out = new LinkedHashMap<>();
        if (boards == null || boards.isBlank()) return out;
        for (String entry : boards.split(",")) {
            String value = entry.trim();
            if (value.isEmpty()) continue;
            int separator = value.indexOf(':');
            String slug = (separator < 0 ? value : value.substring(0, separator)).trim().toLowerCase(Locale.ROOT);
            String company = (separator < 0 ? value : value.substring(separator + 1)).trim();
            if (!slug.isEmpty() && slug.matches("[a-z0-9_-]+")) out.put(slug, company.isEmpty() ? slug : company);
        }
        return out;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }
}
