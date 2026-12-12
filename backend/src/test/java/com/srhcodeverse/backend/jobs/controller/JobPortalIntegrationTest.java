package com.srhcodeverse.backend.jobs.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.repository.*;
import com.srhcodeverse.backend.repository.NotificationRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:jobportal;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=job-portal-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=false",
        "otp.hmac-secret=otp-test-hmac-secret-at-least-32-bytes",
        "codeverse.resume.storage-dir=target/test-resumes"
})
class JobPortalIntegrationTest {

    private static final String ADMIN = "pf-admin";
    private static final String STUDENT = "pf-student";
    private static final String OTHER = "pf-other";
    private static final String TRAINER = "pf-trainer";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private JobApplicationRepository applicationRepository;
    @Autowired private JobApplicationStatusHistoryRepository historyRepository;
    @Autowired private JobInterviewRepository interviewRepository;
    @Autowired private StudentResumeRepository resumeRepository;
    @Autowired private SavedJobRepository savedJobRepository;
    @Autowired private StudentCareerProfileRepository careerProfileRepository;

    @BeforeEach
    void setUp() {
        historyRepository.deleteAll();
        interviewRepository.deleteAll();
        savedJobRepository.deleteAll();
        applicationRepository.deleteAll();
        resumeRepository.deleteAll();
        jobPostingRepository.deleteAll();
        notificationRepository.deleteAll();
        careerProfileRepository.deleteAll();
        for (String name : List.of(ADMIN, STUDENT, OTHER, TRAINER)) {
            userRepository.findByUsername(name).ifPresent(userRepository::delete);
        }

        Role studentRole = ensureRole("STUDENT");
        Role adminRole = ensureRole("SUPER_ADMIN");
        Role trainerRole = ensureRole("TRAINER");
        saveUser(ADMIN, adminRole);
        saveUser(STUDENT, studentRole);
        saveUser(OTHER, studentRole);
        saveUser(TRAINER, trainerRole);
    }

    @Test
    void draftJobIsHiddenAndPublishedJobIsListed() throws Exception {
        createJob("Hidden Draft", JobStatus.DRAFT, null);
        createJob("Visible Role", JobStatus.PUBLISHED, null);

        mockMvc.perform(get("/api/jobs").with(user(STUDENT).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Visible Role"));
    }

    @Test
    void studentAppliesOnceAndDuplicateIsRejected() throws Exception {
        Long jobId = createJob("Apply Role", JobStatus.PUBLISHED, null);

        mockMvc.perform(post("/api/jobs/{id}/applications", jobId)
                        .with(user(STUDENT).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPLIED"));

        mockMvc.perform(post("/api/jobs/{id}/applications", jobId)
                        .with(user(STUDENT).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
    }

    @Test
    void studentCannotReadAnotherStudentsApplication() throws Exception {
        Long jobId = createJob("Ownership Role", JobStatus.PUBLISHED, null);
        Long applicationId = apply(jobId, STUDENT);

        mockMvc.perform(get("/api/student/job-applications/{id}", applicationId)
                        .with(user(OTHER).roles("STUDENT")))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/student/job-applications/{id}", applicationId)
                        .with(user(STUDENT).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recruiterNotes").doesNotExist());
    }

    @Test
    void studentCannotChangeApplicationStatus() throws Exception {
        Long jobId = createJob("Status Role", JobStatus.PUBLISHED, null);
        Long applicationId = apply(jobId, STUDENT);

        mockMvc.perform(patch("/api/admin/jobs/{job}/applications/{app}/status", jobId, applicationId)
                        .with(user(STUDENT).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNDER_REVIEW\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminStatusTransitionsAreValidatedAndRecorded() throws Exception {
        Long jobId = createJob("Transition Role", JobStatus.PUBLISHED, null);
        Long applicationId = apply(jobId, STUDENT);

        mockMvc.perform(patch("/api/admin/jobs/{job}/applications/{app}/status", jobId, applicationId)
                        .with(user(ADMIN).roles("SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SELECTED\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/admin/jobs/{job}/applications/{app}/status", jobId, applicationId)
                        .with(user(ADMIN).roles("SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNDER_REVIEW\",\"publicNote\":\"Looks good\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"));

        mockMvc.perform(get("/api/admin/jobs/{job}/applications/{app}", jobId, applicationId)
                        .with(user(ADMIN).roles("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.history.length()").value(2));
    }

    @Test
    void deadlineIsEnforced() throws Exception {
        Long jobId = createJob("Expired Role", JobStatus.PUBLISHED,
                Map.of("applicationDeadline", LocalDateTime.now().minusDays(1).toString()));

        mockMvc.perform(post("/api/jobs/{id}/applications", jobId)
                        .with(user(STUDENT).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void trainerCannotManageJobs() throws Exception {
        mockMvc.perform(post("/api/admin/jobs")
                        .with(user(TRAINER).roles("TRAINER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody("Trainer Job", new HashMap<>())))
                .andExpect(status().isForbidden());
    }

    @Test
    void eligibilityIsUnknownWithoutProfileThenEligibleWithProfile() throws Exception {
        Long jobId = createJob("Eligible Role", JobStatus.PUBLISHED,
                Map.of("eligibleGraduationYears", "2025", "minCgpa", 7.0, "requiredSkills", "Java"));

        mockMvc.perform(get("/api/jobs/{id}/eligibility", jobId).with(user(STUDENT).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overall").value("POTENTIALLY_ELIGIBLE"));

        Map<String, Object> profile = new HashMap<>();
        profile.put("graduationYear", 2025);
        profile.put("branch", "CSE");
        profile.put("cgpa", 8.5);
        profile.put("skills", "Java, React");
        mockMvc.perform(put("/api/student/career-profile")
                        .with(user(STUDENT).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profile)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/jobs/{id}/eligibility", jobId).with(user(STUDENT).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overall").value("ELIGIBLE"));
    }

    @Test
    void invalidResumeContentIsRejected() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "definitely not a pdf".getBytes());
        mockMvc.perform(multipart("/api/student/resumes").file(file).with(user(STUDENT).roles("STUDENT")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resumeDownloadIsOwnerOnly() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.7\nreal".getBytes());
        String response = mockMvc.perform(multipart("/api/student/resumes")
                        .file(file).with(user(STUDENT).roles("STUDENT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long resumeId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/student/resumes/{id}/download", resumeId)
                        .with(user(OTHER).roles("STUDENT")))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/student/resumes/{id}/download", resumeId)
                        .with(user(STUDENT).roles("STUDENT")))
                .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- helpers

    private Long createJob(String title, JobStatus status, Map<String, Object> overrides) throws Exception {
        Map<String, Object> overridesCopy = overrides == null ? new HashMap<>() : new HashMap<>(overrides);
        String json = mockMvc.perform(post("/api/admin/jobs")
                        .with(user(ADMIN).roles("SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobBody(title, overridesCopy)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long id = objectMapper.readTree(json).get("id").asLong();

        if (status != null && status != JobStatus.DRAFT) {
            mockMvc.perform(patch("/api/admin/jobs/{id}/status", id)
                            .with(user(ADMIN).roles("SUPER_ADMIN"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"" + status.name() + "\"}"))
                    .andExpect(status().isOk());
        }
        return id;
    }

    private String jobBody(String title, Map<String, Object> overrides) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("companyName", "Acme Corp");
        body.put("description", "Build reliable software");
        body.put("employmentType", "FULL_TIME");
        body.put("workArrangement", "REMOTE");
        body.put("location", "Bengaluru");
        body.put("requiredSkills", "Java");
        body.put("resumeRequired", false);
        body.putAll(overrides);
        return objectMapper.writeValueAsString(body);
    }

    private Long apply(Long jobId, String username) throws Exception {
        String response = mockMvc.perform(post("/api/jobs/{id}/applications", jobId)
                        .with(user(username).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private Role ensureRole(String name) {
        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(Role.builder().name(name).build()));
    }

    private void saveUser(String username, Role role) {
        userRepository.save(User.builder()
                .username(username)
                .email(username + "@example.com")
                .passwordHash(passwordEncoder.encode("Passw0rd!"))
                .role(role)
                .build());
    }
}
