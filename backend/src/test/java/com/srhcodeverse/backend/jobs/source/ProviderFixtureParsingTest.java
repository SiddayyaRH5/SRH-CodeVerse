package com.srhcodeverse.backend.jobs.source;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.jobs.service.JobExperienceClassifier;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Parser tests driven by sanitized fixtures of the real provider responses.
 * No test touches a live API.
 */
class ProviderFixtureParsingTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private JsonNode fixture(String name) throws Exception {
        try (InputStream stream = getClass().getClassLoader()
                .getResourceAsStream("fixtures/jobs/" + name)) {
            assertNotNull(stream, "Missing fixture " + name);
            return mapper.readTree(stream);
        }
    }

    @Test
    void ashbyParsesTheConfirmedSoftwareEngineerRole() throws Exception {
        List<JobSource.DiscoveredJob> jobs = new AshbyJobSource(mapper).parse(fixture("ashby-aiprise.json"), "AiPrise");
        assertEquals(2, jobs.size(), "Senior and unlisted roles must be filtered");

        JobSource.DiscoveredJob role = jobs.stream()
                .filter(job -> "3763c791-a387-4078-9ca4-00cbfbf9b1a6".equals(job.externalId()))
                .findFirst().orElseThrow();
        assertEquals("Software Engineer I (Bangalore, India)", role.title());
        assertEquals("AiPrise", role.company());
        assertEquals("Bengaluru", role.location());
        assertEquals("FULL_TIME", role.employmentType());
        assertEquals("https://jobs.ashbyhq.com/aiprise/3763c791-a387-4078-9ca4-00cbfbf9b1a6/application",
                role.applyUrl(), "The employer application URL must be preserved");
        assertNotNull(role.postedAt());
    }

    @Test
    void ashbyHandlesMissingOptionalFields() throws Exception {
        List<JobSource.DiscoveredJob> jobs = new AshbyJobSource(mapper).parse(fixture("ashby-aiprise.json"), "AiPrise");
        JobSource.DiscoveredJob minimal = jobs.stream()
                .filter(job -> "React Developer".equals(job.title())).findFirst().orElseThrow();
        assertNull(minimal.location());
        assertNull(minimal.description());
        assertNull(minimal.postedAt());
        assertEquals("FULL_TIME", minimal.employmentType());
        assertEquals("https://jobs.ashbyhq.com/aiprise/sanitized-minimal-1", minimal.applyUrl());
    }

    @Test
    void leverParsesTheConfirmedAssociateSdeRole() throws Exception {
        List<JobSource.DiscoveredJob> jobs = new LeverJobSource(mapper).parse(fixture("lever-hevodata.json"), "Hevo Data");
        assertEquals(3, jobs.size(), "The manager role is filtered; the duplicate record is kept for ingestion dedupe");

        JobSource.DiscoveredJob role = jobs.stream()
                .filter(job -> "4eccaf98-ba19-42ea-b040-e0976d4dadfe".equals(job.externalId()))
                .findFirst().orElseThrow();
        assertEquals("Associate SDE", role.title());
        assertEquals("Hevo Data", role.company());
        assertEquals("Bangalore, India", role.location());
        assertEquals("FULL_TIME", role.employmentType());
        assertEquals("https://jobs.lever.co/hevodata/4eccaf98-ba19-42ea-b040-e0976d4dadfe", role.applyUrl());
        assertNotNull(role.postedAt());
        assertNotNull(role.description());
    }

    @Test
    void leverHandlesMissingOptionalFields() throws Exception {
        List<JobSource.DiscoveredJob> jobs = new LeverJobSource(mapper).parse(fixture("lever-hevodata.json"), "Hevo Data");
        JobSource.DiscoveredJob minimal = jobs.stream()
                .filter(job -> "Web Developer".equals(job.title())).findFirst().orElseThrow();
        assertNull(minimal.location());
        assertNull(minimal.description());
        assertNull(minimal.postedAt());
    }

    @Test
    void duplicateExternalIdsAreReturnedIdenticallyForIngestionDedupe() throws Exception {
        List<JobSource.DiscoveredJob> jobs = new LeverJobSource(mapper).parse(fixture("lever-hevodata.json"), "Hevo Data");
        List<JobSource.DiscoveredJob> duplicates = jobs.stream()
                .filter(job -> "4eccaf98-ba19-42ea-b040-e0976d4dadfe".equals(job.externalId())).toList();
        assertEquals(2, duplicates.size());
        assertEquals(duplicates.get(0).applyUrl(), duplicates.get(1).applyUrl());
        assertEquals(duplicates.get(0).title(), duplicates.get(1).title());
        assertEquals(duplicates.get(0).location(), duplicates.get(1).location());
    }

    @Test
    void malformedAndEmptyResponsesYieldNoJobs() throws Exception {
        assertEquals(List.of(), new AshbyJobSource(mapper).parse(mapper.readTree("{}"), "AiPrise"));
        assertEquals(List.of(), new AshbyJobSource(mapper).parse(mapper.readTree("{\"jobs\":[]}"), "AiPrise"));
        assertEquals(List.of(), new AshbyJobSource(mapper).parse(mapper.readTree("{\"jobs\":\"not-an-array\"}"), "AiPrise"));
        assertEquals(List.of(), new LeverJobSource(mapper).parse(mapper.readTree("{}"), "Hevo Data"));
        assertEquals(List.of(), new LeverJobSource(mapper).parse(mapper.readTree("[]"), "Hevo Data"));
    }

    @Test
    void classificationOfTheConfirmedRecords() throws Exception {
        JobExperienceClassifier classifier = new JobExperienceClassifier();
        JsonNode ashby = fixture("ashby-aiprise.json").get("jobs").get(0);
        assertEquals(JobExperienceClassifier.NOT_SPECIFIED, classifier.classify(
                null, null, ashby.get("descriptionPlain").asText(), ashby.get("employmentType").asText()),
                "0-2 years is a mixed range and must not be Fresher or Junior");

        JsonNode lever = fixture("lever-hevodata.json").get(0);
        assertEquals(JobExperienceClassifier.NOT_SPECIFIED, classifier.classify(
                null, null, lever.get("descriptionPlain").asText(), "FULL_TIME"),
                "Unspecified experience must stay EXPERIENCE_NOT_SPECIFIED");
    }
}
