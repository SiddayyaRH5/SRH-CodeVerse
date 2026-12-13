package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.service.JobExperienceClassifier;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 2: persistence and public Jobs API integration using the real controller,
 * service and repository (no mocked pipeline).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:jobspersistence;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=jobs-persistence-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=jobs-persistence-hmac-secret-at-least-32b",
        "job.ingestion.feed-urls="
})
class JobsPersistenceApiIntegrationTest {

    private static final String ASHBY_ID = "3763c791-a387-4078-9ca4-00cbfbf9b1a6";
    private static final String ASHBY_URL = "https://jobs.ashbyhq.com/aiprise/" + ASHBY_ID + "/application";
    private static final String LEVER_ID = "4eccaf98-ba19-42ea-b040-e0976d4dadfe";
    private static final String LEVER_URL = "https://jobs.lever.co/hevodata/" + LEVER_ID;

    @Autowired private MockMvc mockMvc;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtUtil jwtUtil;

    private String studentToken;

    @BeforeEach
    void setUp() {
        jobPostingRepository.deleteAll();
        Role role = roleRepository.findByName("STUDENT")
                .orElseGet(() -> roleRepository.save(Role.builder().name("STUDENT").build()));
        String username = "student_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder().username(username).email(username + "@test.dev")
                .passwordHash("encoded").role(role).build());
        studentToken = "Bearer " + jwtUtil.generateToken(username, "STUDENT");
    }

    private JobPosting posting(String title, String company, String location, String url, String externalId,
                               String category, JobStatus status) {
        LocalDateTime now = LocalDateTime.now();
        return JobPosting.builder()
                .title(title).companyName(company).description("A real description for " + title)
                .employmentType(EmploymentType.FULL_TIME).workArrangement(WorkArrangement.ON_SITE)
                .location(location).status(status)
                .experienceCategory(category)
                .sourceName(company.equals("Hevo Data") ? "lever" : "ashby")
                .sourceUrl(url).externalId(externalId).canonicalUrl(url)
                .dedupeKey(UUID.randomUUID().toString())
                .discoveredAt(now).lastVerifiedAt(now).expiresAt(now.plusDays(14))
                .createdAt(now).publishedAt(now)
                .build();
    }

    private JobPosting saveAiPrise() {
        return jobPostingRepository.save(posting("Software Engineer I (Bangalore, India)", "AiPrise",
                "Bengaluru", ASHBY_URL, ASHBY_ID, JobExperienceClassifier.NOT_SPECIFIED, JobStatus.PUBLISHED));
    }

    private JobPosting saveHevo() {
        return jobPostingRepository.save(posting("Associate SDE", "Hevo Data",
                "Bangalore, India", LEVER_URL, LEVER_ID, JobExperienceClassifier.JUNIOR, JobStatus.PUBLISHED));
    }

    @Test
    void persistsBothProviderRecordsWithTheirFields() {
        JobPosting ashby = saveAiPrise();
        JobPosting lever = saveHevo();

        JobPosting storedAshby = jobPostingRepository.findById(ashby.getId()).orElseThrow();
        assertEquals(ASHBY_ID, storedAshby.getExternalId());
        assertEquals(ASHBY_URL, storedAshby.getSourceUrl());
        assertEquals("AiPrise", storedAshby.getCompanyName());
        assertEquals("Bengaluru", storedAshby.getLocation());
        assertEquals(EmploymentType.FULL_TIME, storedAshby.getEmploymentType());
        assertEquals(JobExperienceClassifier.NOT_SPECIFIED, storedAshby.getExperienceCategory());

        JobPosting storedLever = jobPostingRepository.findById(lever.getId()).orElseThrow();
        assertEquals(LEVER_ID, storedLever.getExternalId());
        assertEquals(LEVER_URL, storedLever.getSourceUrl());
        assertEquals(JobExperienceClassifier.JUNIOR, storedLever.getExperienceCategory());
    }

    @Test
    void duplicateDedupeKeyCannotBeInsertedTwice() {
        JobPosting first = saveAiPrise();
        JobPosting duplicate = posting("Software Engineer I (Bangalore, India)", "AiPrise",
                "Bengaluru", ASHBY_URL, ASHBY_ID, JobExperienceClassifier.NOT_SPECIFIED, JobStatus.PUBLISHED);
        duplicate.setDedupeKey(first.getDedupeKey());
        assertThrows(DataIntegrityViolationException.class, () -> jobPostingRepository.saveAndFlush(duplicate));
        assertEquals(1, jobPostingRepository.count());
    }

    @Test
    void updatingAnExistingRecordKeepsOneRowAndItsIdentity() {
        JobPosting saved = saveAiPrise();
        Long id = saved.getId();
        String externalId = saved.getExternalId();
        saved.setTitle("Software Engineer I (Bengaluru, India)");
        saved.setLocation("Bengaluru, Karnataka");
        jobPostingRepository.saveAndFlush(saved);

        assertEquals(1, jobPostingRepository.count());
        JobPosting reloaded = jobPostingRepository.findById(id).orElseThrow();
        assertEquals(externalId, reloaded.getExternalId());
        assertEquals(ASHBY_URL, reloaded.getSourceUrl());
        assertEquals("Bengaluru, Karnataka", reloaded.getLocation());
    }

    @Test
    void publicApiReturnsOnlyPublishedEligibleJobs() throws Exception {
        saveAiPrise();
        saveHevo();
        jobPostingRepository.save(posting("Closed Role", "Hevo Data", "Pune", "https://jobs.lever.co/hevodata/closed",
                "closed-1", JobExperienceClassifier.FRESHER, JobStatus.EXPIRED));

        mockMvc.perform(get("/api/jobs").header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void publicApiFiltersByExperienceCategoryWithoutMixingBands() throws Exception {
        saveAiPrise(); // EXPERIENCE_NOT_SPECIFIED
        saveHevo();    // JUNIOR
        jobPostingRepository.save(posting("Graduate Trainee", "Acme", "Chennai", "https://jobs.acme.test/grad",
                "grad-1", JobExperienceClassifier.FRESHER, JobStatus.PUBLISHED));

        mockMvc.perform(get("/api/jobs").param("experienceCategory", "FRESHER")
                        .header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Graduate Trainee"));

        mockMvc.perform(get("/api/jobs").param("experienceCategory", "JUNIOR")
                        .header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Associate SDE"))
                .andExpect(jsonPath("$.content[0].experienceCategory").value("JUNIOR"));

        mockMvc.perform(get("/api/jobs").header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3));
    }

    @Test
    void publicApiSupportsSearchLocationAndPagination() throws Exception {
        saveAiPrise();
        saveHevo();

        mockMvc.perform(get("/api/jobs").param("q", "Associate").header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].sourceUrl").doesNotExist());
        mockMvc.perform(get("/api/jobs").param("location", "Bengaluru").header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(get("/api/jobs").param("page", "0").param("size", "1")
                        .header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void hevoDescriptionDoesNotEstablishNumericalExperience() {
        JobExperienceClassifier classifier = new JobExperienceClassifier();
        String description = "What you'll own as Associate SDE at Hevo: implement SaaS connectors, "
                + "debug and optimize code under mentorship, contribute to documentation.";
        assertEquals(JobExperienceClassifier.NOT_SPECIFIED,
                classifier.classify(null, null, description, "FULL_TIME"),
                "The Hevo Associate SDE posting did not state a numerical requirement");
    }

    @Test
    void publicApiExposesEmployerApplyUrlsAndHandlesMissingUrls() throws Exception {
        saveAiPrise();
        jobPostingRepository.save(posting("No URL Role", "Acme", "Pune", null, "no-url-1",
                JobExperienceClassifier.NOT_SPECIFIED, JobStatus.PUBLISHED));

        mockMvc.perform(get("/api/jobs").param("q", "Software Engineer I").header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].applyUrl").value(ASHBY_URL));
        mockMvc.perform(get("/api/jobs").param("q", "No URL Role").header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].applyUrl").isEmpty());
    }
}
