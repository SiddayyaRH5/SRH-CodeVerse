package com.srhcodeverse.backend.jobs.source;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Greenhouse public job-board API.
 * https://developers.greenhouse.io/job-board.html
 *
 * Boards are configured as comma-separated {@code slug:Company Name} pairs in
 * JOB_INGESTION_GREENHOUSE_BOARDS. Company names come from configuration, never
 * from guesses.
 */
@Component
public class GreenhouseJobSource implements JobSource {

    static final String API = "https://boards-api.greenhouse.io/v1/boards/";
    private static final Set<String> ALLOWED_HOSTS = Set.of("boards-api.greenhouse.io");

    private final ObjectMapper objectMapper;

    @Value("${job.ingestion.greenhouse-boards:}")
    private String boards;

    public GreenhouseJobSource(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "greenhouse";
    }

    @Override
    public List<DiscoveredJob> fetch(int limit) throws JobSourceException {
        List<DiscoveredJob> jobs = new ArrayList<>();
        for (Map.Entry<String, String> board : boards().entrySet()) {
            if (jobs.size() >= limit) break;
            try {
                String body = ProviderHttp.get(API + board.getKey() + "/jobs?content=true", ALLOWED_HOSTS);
                jobs.addAll(parse(objectMapper.readTree(body), board.getValue()));
            } catch (JobSourceException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new JobSourceException("Invalid Greenhouse response for " + board.getKey() + ": " + ex.getMessage(), ex);
            }
        }
        return jobs.size() > limit ? jobs.subList(0, limit) : jobs;
    }

    List<DiscoveredJob> parse(JsonNode root, String company) {
        List<DiscoveredJob> jobs = new ArrayList<>();
        for (JsonNode node : root.path("jobs")) {
            String title = text(node, "title");
            if (title == null || ProviderHttp.isSeniorTitle(title)) continue;
            String url = text(node, "absolute_url");
            String location = node.path("location").path("name").asText(null);
            String updated = text(node, "updated_at");
            jobs.add(new DiscoveredJob(
                    title, company, location,
                    ProviderHttp.employmentType(null, title), null,
                    null, null,
                    ProviderHttp.stripHtml(text(node, "content")),
                    url, url, text(node, "id"),
                    null, null, null,
                    updated == null ? null : java.time.OffsetDateTime.parse(updated).toLocalDateTime(),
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

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }
}
