package com.srhcodeverse.backend.jobs.source;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Normalization of the three public provider APIs into the ingestion model. */
class ProviderSourcesTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void greenhouseParsesJobsAndSkipsSeniorRoles() throws Exception {
        String body = """
                {"jobs":[
                  {"id":1,"title":"Java Developer","absolute_url":"https://boards.greenhouse.io/acme/jobs/1",
                   "location":{"name":"Bengaluru"},"content":"&lt;p&gt;Build Java services&lt;/p&gt;",
                   "updated_at":"2026-01-01T10:00:00-05:00"},
                  {"id":2,"title":"Senior Java Developer","absolute_url":"https://boards.greenhouse.io/acme/jobs/2",
                   "location":{"name":"Bengaluru"}}
                ]}
                """;
        List<JobSource.DiscoveredJob> jobs = new GreenhouseJobSource(mapper).parse(mapper.readTree(body), "Acme");
        assertEquals(1, jobs.size());
        JobSource.DiscoveredJob job = jobs.get(0);
        assertEquals("Java Developer", job.title());
        assertEquals("Acme", job.company());
        assertEquals("Bengaluru", job.location());
        assertEquals("https://boards.greenhouse.io/acme/jobs/1", job.applyUrl());
        assertEquals("FULL_TIME", job.employmentType());
        assertEquals("Build Java services", job.description());
        assertNotNull(job.postedAt());
        assertNull(job.salaryMin(), "Salary must never be inferred");
    }

    @Test
    void leverParsesJobsAndMapsCommitment() throws Exception {
        String body = """
                [{"id":"abc","text":"Software Engineering Intern","hostedUrl":"https://jobs.lever.co/acme/abc",
                  "createdAt":1767225600000,
                  "categories":{"location":"Hyderabad","team":"Engineering","commitment":"Internship"},
                  "descriptionPlain":"Work on real projects"}]
                """;
        List<JobSource.DiscoveredJob> jobs = new LeverJobSource(mapper).parse(mapper.readTree(body), "Acme");
        assertEquals(1, jobs.size());
        assertEquals("Software Engineering Intern", jobs.get(0).title());
        assertEquals("Hyderabad", jobs.get(0).location());
        assertEquals("INTERNSHIP", jobs.get(0).employmentType());
        assertEquals("https://jobs.lever.co/acme/abc", jobs.get(0).applyUrl());
        assertNotNull(jobs.get(0).postedAt());
    }

    @Test
    void ashbyParsesJobsAndHonoursRemoteFlag() throws Exception {
        String body = """
                {"jobs":[
                  {"id":"x1","title":"React Developer","location":"Remote, India","employmentType":"FullTime",
                   "descriptionPlain":"Build UI","applyUrl":"https://jobs.ashbyhq.com/acme/x1",
                   "publishedAt":"2026-02-01T09:00:00.000Z","isRemote":true,"isListed":true},
                  {"id":"x2","title":"Engineering Manager","location":"Pune","applyUrl":"https://jobs.ashbyhq.com/acme/x2"},
                  {"id":"x3","title":"Hidden Role","location":"Pune","applyUrl":"https://jobs.ashbyhq.com/acme/x3","isListed":false}
                ]}
                """;
        List<JobSource.DiscoveredJob> jobs = new AshbyJobSource(mapper).parse(mapper.readTree(body), "Acme");
        assertEquals(1, jobs.size());
        assertEquals("React Developer", jobs.get(0).title());
        assertEquals("REMOTE", jobs.get(0).workArrangement());
        assertEquals("https://jobs.ashbyhq.com/acme/x1", jobs.get(0).applyUrl());
        assertNotNull(jobs.get(0).postedAt());
    }

    @Test
    void malformedPayloadsYieldNoJobs() throws Exception {
        assertEquals(List.of(), new GreenhouseJobSource(mapper).parse(mapper.readTree("{}"), "Acme"));
        assertEquals(List.of(), new LeverJobSource(mapper).parse(mapper.readTree("{}"), "Acme"));
        assertEquals(List.of(), new AshbyJobSource(mapper).parse(mapper.readTree("{}"), "Acme"));
    }

    @Test
    void seniorTitlesAreFiltered() {
        assertTrue(ProviderHttp.isSeniorTitle("Senior Backend Engineer"));
        assertTrue(ProviderHttp.isSeniorTitle("Engineering Manager"));
        assertTrue(ProviderHttp.isSeniorTitle("Staff Software Engineer"));
        assertFalse(ProviderHttp.isSeniorTitle("Associate Software Engineer"));
        assertFalse(ProviderHttp.isSeniorTitle("Graduate Engineer Trainee"));
        assertFalse(ProviderHttp.isSeniorTitle("Java Developer"));
    }
}
