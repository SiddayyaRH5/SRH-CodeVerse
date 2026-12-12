package com.srhcodeverse.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.repository.NotificationRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase E1: assignment authoring, student submissions, grading and authorization.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:assignments;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=assignments-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=assignments-hmac-secret-at-least-32-bytes"
})
class AssignmentIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseProgressRepository progressRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private JwtUtil jwtUtil;

    private String trainerOne;
    private String trainerTwo;
    private String studentOne;
    private String studentTwo;

    @BeforeEach
    void setUp() {
        trainerOne = userWithRole("TRAINER");
        trainerTwo = userWithRole("TRAINER");
        studentOne = userWithRole("STUDENT");
        studentTwo = userWithRole("STUDENT");
    }

    // --------------------------------------------------------------- helpers

    private String userWithRole(String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(Role.builder().name(roleName).build()));
        String username = roleName.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder()
                .username(username).email(username + "@test.dev")
                .passwordHash("encoded-secret-not-exposed").role(role).build());
        return username;
    }

    private String auth(String username, String role) {
        return "Bearer " + jwtUtil.generateToken(username, role);
    }

    private String tokenOne() { return auth(trainerOne, "TRAINER"); }
    private String tokenTwo() { return auth(trainerTwo, "TRAINER"); }
    private String tokenStudentOne() { return auth(studentOne, "STUDENT"); }
    private String tokenStudentTwo() { return auth(studentTwo, "STUDENT"); }

    private String slug() { return "assignments-" + UUID.randomUUID().toString().substring(0, 8); }

    private String createCourse(String username, String role) throws Exception {
        String slug = slug();
        mockMvc.perform(post("/api/trainer/courses").header("Authorization", auth(username, role))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"slug":"%s","title":"Assignment course","shortDescription":"Short",
                                 "detailedDescription":"Detailed","category":"Java","courseType":"FREE","published":false}
                                """.formatted(slug)))
                .andExpect(status().isOk());
        return slug;
    }

    private Course course(String slug) {
        return courseRepository.findBySlug(slug).orElseThrow();
    }

    private User user(String username) {
        return userRepository.findByUsername(username).orElseThrow();
    }

    private void enroll(String slug, String studentUsername) {
        progressRepository.save(CourseProgress.builder()
                .user(user(studentUsername)).course(course(slug))
                .completedLessonIds("").xpEarned(0).build());
    }

    private String trainerBase(String slug) { return "/api/trainer/courses/" + slug + "/assignments"; }
    private String studentBase(String slug) { return "/api/courses/" + slug + "/assignments"; }

    private String assignmentJson(String title, int max, int passing, String types, String dueAt) {
        String extra = dueAt == null
                ? ""
                : ",\"dueAt\":\"" + dueAt + "\",\"lateSubmissionAllowed\":true";
        return """
                {"title":"%s","description":"Description","instructions":"Do the work",
                 "maxMarks":%d,"passingMarks":%d,"allowedSubmissionTypes":"%s"%s}
                """.formatted(title, max, passing, types, extra);
    }

    private long createAssignment(String token, String slug, String json) throws Exception {
        String body = mockMvc.perform(post(trainerBase(slug)).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void publish(String token, String slug, long assignmentId, boolean published) throws Exception {
        mockMvc.perform(patch(trainerBase(slug) + "/" + assignmentId + "/publish")
                        .param("published", String.valueOf(published))
                        .header("Authorization", token))
                .andExpect(status().isOk());
    }

    private long submit(String token, String slug, long assignmentId, String json) throws Exception {
        String body = mockMvc.perform(post(studentBase(slug) + "/" + assignmentId + "/submissions")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private String publishedAssignment(String slug, String title) throws Exception {
        long id = createAssignment(tokenOne(), slug, assignmentJson(title, 10, 5, "TEXT,CODE,LINK", null));
        publish(tokenOne(), slug, id, true);
        return String.valueOf(id);
    }

    // ------------------------------------------------------- trainer authoring

    @Test
    void trainerCreatesAndReadsAssignment() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long id = createAssignment(tokenOne(), slug,
                assignmentJson("Essay", 20, 10, "TEXT", null));
        mockMvc.perform(get(trainerBase(slug) + "/" + id).header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.maxMarks").value(20));
        mockMvc.perform(get(trainerBase(slug)).header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void trainerCannotCreateAssignmentForAnotherTrainersCourse() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(post(trainerBase(slug)).header("Authorization", tokenTwo())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignmentJson("Hijack", 10, 5, "TEXT", null)))
                .andExpect(status().isForbidden());
    }

    @Test
    void trainerCannotReadOrGradeAnotherTrainersAssignment() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long id = createAssignment(tokenOne(), slug, assignmentJson("Mine", 10, 5, "TEXT", null));
        mockMvc.perform(get(trainerBase(slug) + "/" + id).header("Authorization", tokenTwo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(trainerBase(slug) + "/" + id + "/submissions").header("Authorization", tokenTwo()))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidAssignmentFieldsAreRejected() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(post(trainerBase(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignmentJson("Bad", 10, 11, "TEXT", null)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(trainerBase(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignmentJson("Bad", 10, 5, "ESSAY", null)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(trainerBase(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------ visibility & enrollment

    @Test
    void draftAssignmentIsHiddenFromStudents() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long id = createAssignment(tokenOne(), slug, assignmentJson("Draft", 10, 5, "TEXT", null));

        mockMvc.perform(get(studentBase(slug)).header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(studentBase(slug) + "/" + id).header("Authorization", tokenStudentOne()))
                .andExpect(status().isNotFound());
    }

    @Test
    void publishedAssignmentIsVisibleToEnrolledStudentOnly() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long id = createAssignment(tokenOne(), slug, assignmentJson("Live", 10, 5, "TEXT", null));
        publish(tokenOne(), slug, id, true);

        mockMvc.perform(get(studentBase(slug)).header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Live"));

        mockMvc.perform(get(studentBase(slug)).header("Authorization", tokenStudentTwo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(studentBase(slug)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotUseTrainerAssignmentApis() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(trainerBase(slug)).header("Authorization", tokenStudentOne()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(trainerBase(slug) + "/1/submissions").header("Authorization", tokenStudentOne()))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------ submissions

    @Test
    void studentSubmitsAndTrainerIsNotified() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long id = Long.parseLong(publishedAssignment(slug, "Submit me"));

        long submissionId = submit(tokenStudentOne(), slug, id,
                "{\"submissionType\":\"TEXT\",\"content\":\"My answer\"}");
        assertTrue(submissionId > 0);
        mockMvc.perform(get(studentBase(slug) + "/" + id + "/my-submission")
                        .header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$[0].attemptNumber").value(1));

        assertTrue(notificationRepository.findByRecipientOrderByCreatedAtDesc(user(trainerOne)).stream()
                .anyMatch(notification -> notification.getTitle().startsWith("New submission")));
    }

    @Test
    void attemptPolicyPreventsDuplicateSubmissions() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long id = Long.parseLong(publishedAssignment(slug, "One attempt"));
        submit(tokenStudentOne(), slug, id, "{\"submissionType\":\"TEXT\",\"content\":\"First\"}");
        mockMvc.perform(post(studentBase(slug) + "/" + id + "/submissions")
                        .header("Authorization", tokenStudentOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionType\":\"TEXT\",\"content\":\"Second\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void multipleAttemptsPreserveHistory() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long id = createAssignment(tokenOne(), slug, """
                {"title":"Two attempts","description":"d","maxMarks":10,"passingMarks":5,"maxAttempts":2}
                """);
        publish(tokenOne(), slug, id, true);
        submit(tokenStudentOne(), slug, id, "{\"submissionType\":\"TEXT\",\"content\":\"First\"}");
        submit(tokenStudentOne(), slug, id, "{\"submissionType\":\"TEXT\",\"content\":\"Second\"}");
        mockMvc.perform(get(studentBase(slug) + "/" + id + "/my-submission")
                        .header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].attemptNumber").value(2))
                .andExpect(jsonPath("$[1].attemptNumber").value(1));
    }

    @Test
    void lateSubmissionRulesAreEnforced() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long noLate = createAssignment(tokenOne(), slug,
                assignmentJson("Strict", 10, 5, "TEXT", "2020-01-01T00:00:00"));
        // Override the helper's late flag: this assignment does not allow late work.
        mockMvc.perform(put(trainerBase(slug) + "/" + noLate).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"title":"Strict","description":"d","maxMarks":10,"passingMarks":5,
                                 "allowedSubmissionTypes":"TEXT","dueAt":"2020-01-01T00:00:00",
                                 "lateSubmissionAllowed":false}
                                """))
                .andExpect(status().isOk());
        publish(tokenOne(), slug, noLate, true);
        mockMvc.perform(post(studentBase(slug) + "/" + noLate + "/submissions")
                        .header("Authorization", tokenStudentOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionType\":\"TEXT\",\"content\":\"Late\"}"))
                .andExpect(status().isConflict());

        long lateAllowed = createAssignment(tokenOne(), slug,
                assignmentJson("Lenient", 10, 5, "TEXT", "2020-01-01T00:00:00"));
        publish(tokenOne(), slug, lateAllowed, true);
        mockMvc.perform(post(studentBase(slug) + "/" + lateAllowed + "/submissions")
                        .header("Authorization", tokenStudentOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionType\":\"TEXT\",\"content\":\"Late ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.late").value(true));
    }

    @Test
    void submissionTypeAndPayloadAreValidated() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long textOnly = createAssignment(tokenOne(), slug, assignmentJson("Text only", 10, 5, "TEXT", null));
        publish(tokenOne(), slug, textOnly, true);
        mockMvc.perform(post(studentBase(slug) + "/" + textOnly + "/submissions")
                        .header("Authorization", tokenStudentOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionType\":\"CODE\",\"codeContent\":\"class A {}\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(studentBase(slug) + "/" + textOnly + "/submissions")
                        .header("Authorization", tokenStudentOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionType\":\"TEXT\",\"content\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void linkSubmissionRequiresHttpUrl() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long id = createAssignment(tokenOne(), slug, assignmentJson("Link", 10, 5, "LINK", null));
        publish(tokenOne(), slug, id, true);
        mockMvc.perform(post(studentBase(slug) + "/" + id + "/submissions")
                        .header("Authorization", tokenStudentOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionType\":\"LINK\",\"externalUrl\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());
        submit(tokenStudentOne(), slug, id,
                "{\"submissionType\":\"LINK\",\"externalUrl\":\"https://example.com/project\"}");
    }

    @Test
    void studentsOnlySeeTheirOwnSubmissions() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        enroll(slug, studentTwo);
        long id = Long.parseLong(publishedAssignment(slug, "Own only"));
        submit(tokenStudentOne(), slug, id, "{\"submissionType\":\"TEXT\",\"content\":\"Mine\"}");
        mockMvc.perform(get(studentBase(slug) + "/" + id + "/my-submission")
                        .header("Authorization", tokenStudentTwo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // --------------------------------------------------------------- grading

    private long gradedSubmission(String slug) throws Exception {
        enroll(slug, studentOne);
        long assignmentId = Long.parseLong(publishedAssignment(slug, "Grade me"));
        return submit(tokenStudentOne(), slug, assignmentId,
                "{\"submissionType\":\"TEXT\",\"content\":\"Answer\"}");
    }

    @Test
    void trainerGradesSubmissionWithFeedback() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long submissionId = gradedSubmission(slug);
        long assignmentId = assignmentIdOf(slug);

        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksAwarded\":8,\"feedback\":\"Good work\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.marksAwarded").value(8))
                .andExpect(jsonPath("$.gradeHistory.length()").value(1));

        assertTrue(notificationRepository.findByRecipientOrderByCreatedAtDesc(user(studentOne)).stream()
                .anyMatch(notification -> notification.getTitle().startsWith("Assignment graded")));
    }

    @Test
    void marksAreValidated() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long submissionId = gradedSubmission(slug);
        long assignmentId = assignmentIdOf(slug);
        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksAwarded\":11}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksAwarded\":-1}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"No marks\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void trainerCannotGradeAnotherTrainersAssignment() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long submissionId = gradedSubmission(slug);
        long assignmentId = assignmentIdOf(slug);
        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenTwo())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksAwarded\":5}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void resubmissionRequestRequiresFeedbackAndKeepsGradeHistory() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long submissionId = gradedSubmission(slug);
        long assignmentId = assignmentIdOf(slug);
        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksAwarded\":4,\"feedback\":\"First review\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestResubmission\":true}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestResubmission\":true,\"feedback\":\"Please improve\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESUBMISSION_REQUESTED"))
                .andExpect(jsonPath("$.gradeHistory.length()").value(2));
    }

    @Test
    void submissionFiltersWork() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long submissionId = gradedSubmission(slug);
        long assignmentId = assignmentIdOf(slug);
        mockMvc.perform(post(trainerBase(slug) + "/" + assignmentId + "/submissions/" + submissionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"marksAwarded\":7}"))
                .andExpect(status().isOk());

        mockMvc.perform(get(trainerBase(slug) + "/" + assignmentId + "/submissions")
                        .param("status", "GRADED").header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get(trainerBase(slug) + "/" + assignmentId + "/submissions")
                        .param("status", "SUBMITTED").header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(trainerBase(slug) + "/" + assignmentId + "/submissions")
                        .param("search", studentOne).header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // ------------------------------------------------- archival & admin rules

    @Test
    void archiveHidesAssignmentFromStudents() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enroll(slug, studentOne);
        long id = Long.parseLong(publishedAssignment(slug, "Archive me"));
        mockMvc.perform(delete(trainerBase(slug) + "/" + id).header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        mockMvc.perform(get(studentBase(slug)).header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void adminRetainsAccessAndLegacyCoursesStayAdminManaged() throws Exception {
        String admin = userWithRole("ADMIN");
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(trainerBase(slug)).header("Authorization", auth(admin, "ADMIN")))
                .andExpect(status().isOk());

        String legacySlug = slug();
        courseRepository.save(Course.builder()
                .slug(legacySlug).title("Legacy").shortDescription("Legacy").detailedDescription("Legacy")
                .category("Java").difficulty("BEGINNER").level("Beginner").owner(null).build());
        mockMvc.perform(get(trainerBase(legacySlug)).header("Authorization", tokenOne()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(trainerBase(legacySlug)).header("Authorization", auth(admin, "ADMIN")))
                .andExpect(status().isOk());
    }

    private long assignmentIdOf(String slug) throws Exception {
        String body = mockMvc.perform(get(trainerBase(slug)).header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode assignments = objectMapper.readTree(body);
        assertEquals(1, assignments.size());
        return assignments.get(0).get("id").asLong();
    }
}
