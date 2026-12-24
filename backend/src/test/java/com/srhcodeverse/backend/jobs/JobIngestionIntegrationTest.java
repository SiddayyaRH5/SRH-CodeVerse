package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import com.srhcodeverse.backend.jobs.repository.JobIngestionRunRepository;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.service.JobExpiryService;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import com.srhcodeverse.backend.jobs.source.JobSource;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(JobIngestionIntegrationTest.StubSources.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:jobsingestion;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=jobs-ingestion-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=jobs-ingestion-hmac-secret-at-least-32b",
        "job.ingestion.enabled=true",
        "job.ingestion.feed-urls="
})
class JobIngestionIntegrationTest {

    @TestConfiguration
    static class StubSources {
        @Bean
        StubJobSource stubJobSource() {
            return new StubJobSource();
        }
    }

    static class StubJobSource implements JobSource {
        final List<DiscoveredJob> jobs = new ArrayList<>();
        boolean fail = false;
        CountDownLatch entered;
        CountDownLatch release;

        @Override
        public String name() {
            return "stub";
        }

        @Override
        public List<DiscoveredJob> fetch(int limit) throws JobSourceException {
            if (entered != null) entered.countDown();
            if (release != null) {
                try {
                    release.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
            if (fail) throw new JobSourceException("stub source failure");
            return jobs.stream().limit(limit).toList();
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private StubJobSource stub;
    @Autowired private JobIngestionService ingestionService;
    @Autowired private JobExpiryService expiryService;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private JobIngestionRunRepository runRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtUtil jwtUtil;

    private String adminToken;
    private String studentToken;
    private String trainerToken;

    @BeforeEach
    void setUp() {
        jobPostingRepository.deleteAll();
        runRepository.deleteAll();
        stub.jobs.clear();
        stub.fail = false;
        stub.entered = null;
        stub.release = null;
        adminToken = tokenFor("ADMIN");
        studentToken = tokenFor("STUDENT");
        trainerToken = tokenFor("TRAINER");
    }

    private String tokenFor(String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(Role.builder().name(roleName).build()));
        String username = roleName.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder().username(username).email(username + "@test.dev")
                .passwordHash("encoded").role(role).build());
        return "Bearer " + jwtUtil.generateToken(username, roleName);
    }

    private JobSource.DiscoveredJob job(String title, String company, String location, String url) {
        return new JobSource.DiscoveredJob(title, company, location, "FULL_TIME", "ON_SITE",
                "0-2 years", 1, "A validated job description", url, url, UUID.randomUUID().toString(),
                null, null, "INR", null, null, "Java,Spring");
    }

    @Test
    void publishesValidJobsWithMetadata() {
        stub.jobs.addAll(List.of(
                job("Java Developer", "Acme", "Bengaluru", "https://jobs.acme.test/1"),
                job("Spring Boot Developer", "Beta", "Hyderabad", "https://jobs.beta.test/2"),
                job("React Developer", "Gamma", "Remote, India", "https://jobs.gamma.test/3")));
        Map<String, Object> summary = ingestionService.runIngestion("MANUAL");
        assertEquals(3, summary.get("published"));
        assertEquals(3, jobPostingRepository.countByStatus(JobStatus.PUBLISHED));
        JobPosting saved = jobPostingRepository.findByDedupeKey(
                jobPostingRepository.findAll().get(0).getDedupeKey()).orElseThrow();
        assertNotNull(saved.getExpiresAt());
        assertNotNull(saved.getDiscoveredAt());
        assertEquals("stub", saved.getSourceName());
        assertEquals("FRESHER", saved.getExperienceCategory(),
                "A 1-year source requirement must classify as FRESHER");
    }

    @Test
    void capsAtTwentyNewJobsPerRun() {
        for (int index = 0; index < 25; index++) {
            stub.jobs.add(job("Developer " + index, "Company " + index, "Pune",
                    "https://jobs.example.test/" + index));
        }
        Map<String, Object> summary = ingestionService.runIngestion("MANUAL");
        assertEquals(20, summary.get("published"));
        assertEquals(20, jobPostingRepository.countByStatus(JobStatus.PUBLISHED));
    }

    @Test
    void rejectsInvalidJobs() {
        stub.jobs.addAll(List.of(
                job("No company", "", "Bengaluru", "https://jobs.example.test/a"),
                job("Bad url", "Acme", "Bengaluru", "javascript:alert(1)"),
                new JobSource.DiscoveredJob("Expired", "Acme", "Pune", "FULL_TIME", "ON_SITE",
                        null, null, "Description", "https://jobs.example.test/c", null, null,
                        null, null, null, null, LocalDateTime.now().minusDays(1), null)));
        Map<String, Object> summary = ingestionService.runIngestion("MANUAL");
        assertEquals(0, summary.get("published"));
        assertEquals(3, summary.get("rejected"));
    }

    @Test
    void skipsDuplicatesAcrossRuns() {
        stub.jobs.add(job("Java Developer", "Acme", "Bengaluru", "https://jobs.acme.test/1"));
        ingestionService.runIngestion("MANUAL");
        Map<String, Object> second = ingestionService.runIngestion("MANUAL");
        assertEquals(0, second.get("published"));
        assertEquals(1, second.get("duplicates"));
        assertEquals(1, jobPostingRepository.count());
    }

    @Test
    void dedupesTrackingParameters() {
        stub.jobs.add(job("Java Developer", "Acme", "Bengaluru", "https://jobs.acme.test/1"));
        ingestionService.runIngestion("MANUAL");
        stub.jobs.clear();
        stub.jobs.add(job("Java Developer", "Acme", "Bengaluru",
                "https://jobs.acme.test/1?utm_source=feed&gclid=abc"));
        Map<String, Object> second = ingestionService.runIngestion("MANUAL");
        assertEquals(0, second.get("published"));
        assertEquals(1, second.get("duplicates"));
    }

    @Test
    void sourceFailureIsRecordedAndDoesNotAbortTheRun() {
        stub.fail = true;
        Map<String, Object> summary = ingestionService.runIngestion("MANUAL");
        assertEquals("PARTIAL", summary.get("status"));
        assertEquals(0, summary.get("published"));
        assertTrue(String.valueOf(summary.get("sourceStats")).contains("stub source failure"));

        stub.fail = false;
        stub.jobs.add(job("Java Developer", "Acme", "Bengaluru", "https://jobs.acme.test/1"));
        assertEquals(1, ingestionService.runIngestion("MANUAL").get("published"));
    }

    @Test
    void concurrentRunsAreRejected() throws Exception {
        stub.entered = new CountDownLatch(1);
        stub.release = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> first = executor.submit(() -> ingestionService.runIngestion("MANUAL"));
            assertTrue(stub.entered.await(10, TimeUnit.SECONDS));
            ResponseStatusException conflict = assertThrows(ResponseStatusException.class,
                    () -> ingestionService.runIngestion("MANUAL"));
            assertEquals(409, conflict.getStatusCode().value());
            stub.release.countDown();
            first.get(15, TimeUnit.SECONDS);
        } finally {
            stub.release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void expiryMarksStalePublishedJobsWithoutDeletingThem() {
        JobPosting job = publishedJob("Old job", "https://jobs.acme.test/old");
        job.setExpiresAt(LocalDateTime.now().minusDays(1));
        jobPostingRepository.save(job);

        assertEquals(1, expiryService.expireStaleJobs());
        JobPosting expired = jobPostingRepository.findById(job.getId()).orElseThrow();
        assertEquals(JobStatus.EXPIRED, expired.getStatus());
    }

    @Test
    void expiryLeavesFreshJobsPublished() {
        JobPosting job = publishedJob("Fresh job", "https://jobs.acme.test/fresh");
        job.setExpiresAt(LocalDateTime.now().plusDays(5));
        jobPostingRepository.save(job);
        assertEquals(0, expiryService.expireStaleJobs());
        assertEquals(JobStatus.PUBLISHED, jobPostingRepository.findById(job.getId()).orElseThrow().getStatus());
    }

    @Test
    void adminEndpointsAreProtected() throws Exception {
        String orgAdminToken = tokenFor("ORG_ADMIN");
        String superAdminToken = tokenFor("SUPER_ADMIN");

        mockMvc.perform(get("/api/admin/jobs/ingestion/status").header("Authorization", studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/jobs/ingestion/status").header("Authorization", trainerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/jobs/ingestion/run").header("Authorization", studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/jobs/ingestion/expire").header("Authorization", studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/jobs/ingestion/status"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/jobs/ingestion/run"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/jobs/ingestion/status").header("Authorization", adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/jobs/ingestion/status").header("Authorization", orgAdminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/jobs/ingestion/status").header("Authorization", superAdminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/jobs/ingestion/expire").header("Authorization", adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void adminCanTriggerIngestionAndSeeRunHistory() throws Exception {
        stub.jobs.add(job("Java Developer", "Acme", "Bengaluru", "https://jobs.acme.test/1"));
        mockMvc.perform(post("/api/admin/jobs/ingestion/run").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.runId").exists())
                .andExpect(jsonPath("$.published").value(1));
        mockMvc.perform(get("/api/admin/jobs/ingestion/runs").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].triggerType").value("MANUAL"));
        mockMvc.perform(get("/api/admin/jobs/ingestion/status").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActiveJobs").value(1));
    }

    @Test
    void publicSearchExcludesExpiredJobs() throws Exception {
        jobPostingRepository.save(publishedJob("Visible Java Role", "https://jobs.acme.test/visible"));
        JobPosting expired = publishedJob("Hidden Expired Role", "https://jobs.acme.test/expired");
        expired.setStatus(JobStatus.EXPIRED);
        jobPostingRepository.save(expired);

        String body = mockMvc.perform(get("/api/jobs").header("Authorization", studentToken)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(body.contains("Visible Java Role"));
        assertFalse(body.contains("Hidden Expired Role"));
    }

    @Test
    void publicSearchFiltersByExperienceCategory() throws Exception {
        JobPosting fresher = publishedJob("Fresher Java Role", "https://jobs.acme.test/fresher");
        fresher.setExperienceCategory("FRESHER");
        jobPostingRepository.save(fresher);
        JobPosting junior = publishedJob("Junior Java Role", "https://jobs.acme.test/junior");
        junior.setExperienceCategory("JUNIOR");
        jobPostingRepository.save(junior);

        String body = mockMvc.perform(get("/api/jobs").param("experienceCategory", "FRESHER")
                        .header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(body.contains("Fresher Java Role"));
        assertFalse(body.contains("Junior Java Role"));
    }
    @Test
    void repeatedIngestionUpdatesTheExistingRecordInPlace() {
        stub.jobs.add(job("Java Developer", "Acme", "Bengaluru", "https://jobs.acme.test/update"));
        ingestionService.runIngestion("MANUAL");
        Long id = jobPostingRepository.findAll().get(0).getId();
        String originalUrl = jobPostingRepository.findById(id).orElseThrow().getSourceUrl();

        stub.jobs.clear();
        stub.jobs.add(new JobSource.DiscoveredJob("Java Developer", "Acme", "Bengaluru", "FULL_TIME", "REMOTE",
                "3 years", 3, "Updated description", "https://jobs.acme.test/update", null, "ext-1",
                null, null, "INR", null, null, "Java,Spring"));
        Map<String, Object> second = ingestionService.runIngestion("MANUAL");

        assertEquals(0, second.get("published"));
        assertEquals(1, second.get("duplicates"));
        assertEquals(1, jobPostingRepository.count());
        JobPosting updated = jobPostingRepository.findById(id).orElseThrow();
        assertEquals("Updated description", updated.getDescription());
        assertEquals(3, updated.getRequiredExperienceYears());
        assertEquals("EXPERIENCED", updated.getExperienceCategory());
        assertEquals(WorkArrangement.REMOTE, updated.getWorkArrangement());
        assertEquals(originalUrl, updated.getSourceUrl(), "A null source URL must not erase the original");
    }
    private JobPosting publishedJob(String title, String url) {
        return JobPosting.builder()
                .title(title).companyName("Acme").description("Description")
                .employmentType(EmploymentType.FULL_TIME).workArrangement(WorkArrangement.ON_SITE)
                .location("Bengaluru").status(JobStatus.PUBLISHED)
                .createdAt(LocalDateTime.now()).publishedAt(LocalDateTime.now())
                .sourceName("stub").sourceUrl(url).canonicalUrl(url)
                .dedupeKey(UUID.randomUUID().toString()).discoveredAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(14))
                .build();
    }
}
