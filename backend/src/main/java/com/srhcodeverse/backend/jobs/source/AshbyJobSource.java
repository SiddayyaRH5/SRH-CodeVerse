package com.srhcodeverse.backend.jobs.source;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Ashby public job-posting API. https://developers.ashbyhq.com/docs/public-job-posting-api
 *
 * Boards are configured as {@code slug:Company Name} pairs in
 * JOB_INGESTION_ASHBY_BOARDS. Compensation is only mapped when the employer
 * supplies numeric values; otherwise salary stays empty.
 */
@Component
public class AshbyJobSource implements JobSource {

    static final String API = "https://api.ashbyhq.com/posting-api/job-board/";
    private static final Set<String> ALLOWED_HOSTS = Set.of("api.ashbyhq.com");

    private final ObjectMapper objectMapper;

    @Value("${job.ingestion.ashby-boards:}")
    private String boards;

    public AshbyJobSource(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "ashby";
    }

    @Override
    public List<DiscoveredJob> fetch(int limit) throws JobSourceException {
        List<DiscoveredJob> jobs = new ArrayList<>();
        for (Map.Entry<String, String> board : boards().entrySet()) {
            if (jobs.size() >= limit) break;
            try {
                String body = ProviderHttp.get(API + board.getKey() + "?includeCompensation=true", ALLOWED_HOSTS);
                jobs.addAll(parse(objectMapper.readTree(body), board.getValue()));
            } catch (JobSourceException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new JobSourceException("Invalid Ashby response for " + board.getKey() + ": " + ex.getMessage(), ex);
            }
        }
        return jobs.size() > limit ? jobs.subList(0, limit) : jobs;
    }

    List<DiscoveredJob> parse(JsonNode root, String company) {
        List<DiscoveredJob> jobs = new ArrayList<>();
        for (JsonNode node : root.path("jobs")) {
            if (node.has("isListed") && !node.get("isListed").asBoolean(true)) continue;
            String title = text(node, "title");
            if (title == null || ProviderHttp.isSeniorTitle(title)) continue;
            String url = text(node, "applyUrl");
            if (url == null) url = text(node, "jobUrl");
            String description = text(node, "descriptionPlain");
            if (description == null) description = ProviderHttp.stripHtml(text(node, "descriptionHtml"));
            String published = text(node, "publishedAt");
            jobs.add(new DiscoveredJob(
                    title, company, text(node, "location"),
                    ProviderHttp.employmentType(text(node, "employmentType"), title),
                    Boolean.TRUE.equals(node.path("isRemote").asBoolean(false)) ? "REMOTE" : null,
                    null, null, description, url, url, text(node, "id"),
                    null, null, null,
                    published == null ? null : parseDate(published),
                    null, null));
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

    /** Ashby sends ISO offsets (e.g. +00:00) or Z; tolerate both without failing the record. */
    static LocalDateTime parseDate(String value) {
        try {
            return LocalDateTime.parse(value);
        } catch (Exception ignored) {
            try {
                return java.time.OffsetDateTime.parse(value).toLocalDateTime();
            } catch (Exception invalid) {
                return null;
            }
        }
    }
    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }
}
