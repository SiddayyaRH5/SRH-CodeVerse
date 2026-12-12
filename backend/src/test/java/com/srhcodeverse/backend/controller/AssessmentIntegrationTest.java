package com.srhcodeverse.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.AssessmentAttempt;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.AssessmentAttemptRepository;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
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

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase E2: assessment authoring, secure attempts, server-side expiry,
 * auto-grading, manual grading and result visibility.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:assessments;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=assessments-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=assessments-hmac-secret-at-least-32b"
})
class AssessmentIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseProgressRepository progressRepository;
    @Autowired private AssessmentAttemptRepository attemptRepository;
    @Autowired private JwtUtil jwtUtil;

    private String trainerOne;
    private String trainerTwo;
    private String studentOne;
    private String studentTwo;
    private String courseSlug;

    @BeforeEach
    void setUp() throws Exception {
        trainerOne = userWithRole("TRAINER");
        trainerTwo = userWithRole("TRAINER");
        studentOne = userWithRole("STUDENT");
        studentTwo = userWithRole("STUDENT");
        courseSlug = createCourse();
        enroll(studentOne);
    }

    private String userWithRole(String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(Role.builder().name(roleName).build()));
        String username = roleName.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder().username(username).email(username + "@test.dev")
                .passwordHash("encoded-secret").role(role).build());
        return username;
    }

    private String auth(String username, String role) { return "Bearer " + jwtUtil.generateToken(username, role); }
    private String tokenOne() { return auth(trainerOne, "TRAINER"); }
    private String tokenTwo() { return auth(trainerTwo, "TRAINER"); }
    private String tokenStudentOne() { return auth(studentOne, "STUDENT"); }
    private String tokenStudentTwo() { return auth(studentTwo, "STUDENT"); }

    private String createCourse() throws Exception {
        String slug = "assess-" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/trainer/courses").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"slug":"%s","title":"Assessment course","shortDescription":"Short",
                                 "detailedDescription":"Detailed","category":"Java","courseType":"FREE","published":false}
                                """.formatted(slug)))
                .andExpect(status().isOk());
        return slug;
    }

    private Course course() { return courseRepository.findBySlug(courseSlug).orElseThrow(); }
    private User user(String username) { return userRepository.findByUsername(username).orElseThrow(); }

    private void enroll(String username) {
        progressRepository.save(CourseProgress.builder().user(user(username)).course(course())
                .completedLessonIds("").xpEarned(0).build());
    }

    private String trainerBase() { return "/api/trainer/courses/" + courseSlug + "/assessments"; }
    private String studentBase() { return "/api/courses/" + courseSlug + "/assessments"; }

    private String assessmentJson(String title, int duration, int passing, int attempts, String visibility) {
        return """
                {"title":"%s","description":"Description","instructions":"Read carefully",
                 "durationMinutes":%d,"passingMarks":%d,"maxAttempts":%d%s}
                """.formatted(title, duration, passing, attempts,
                visibility == null ? "" : ",\"resultVisibility\":\"" + visibility + "\"");
    }

    private long createAssessment(String token, String json) throws Exception {
        String body = mockMvc.perform(post(trainerBase()).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private String questionJson(String type, String prompt, String options, String answer, int marks, int negative) {
        return """
                {"type":"%s","prompt":"%s","options":%s,"correctAnswer":%s,"marks":%d,"negativeMarks":%d,
                 "explanation":"Because it is correct"}
                """.formatted(type, prompt, options, answer, marks, negative);
    }

    private long addQuestion(String token, long assessmentId, String json) throws Exception {
        String body = mockMvc.perform(post(trainerBase() + "/" + assessmentId + "/questions")
                        .header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void publish(long assessmentId) throws Exception {
        mockMvc.perform(patch(trainerBase() + "/" + assessmentId + "/publish").param("published", "true")
                        .header("Authorization", tokenOne()))
                .andExpect(status().isOk());
    }

    private long startAttempt(String token, long assessmentId) throws Exception {
        String body = mockMvc.perform(post(studentBase() + "/" + assessmentId + "/attempts")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private JsonNode submit(String token, long assessmentId, long attemptId) throws Exception {
        String body = mockMvc.perform(post(studentBase() + "/" + assessmentId + "/attempts/" + attemptId + "/submit")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private void saveAnswer(String token, long assessmentId, long attemptId, long questionId, String json)
            throws Exception {
        mockMvc.perform(put(studentBase() + "/" + assessmentId + "/attempts/" + attemptId + "/answers")
                        .header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());
    }

    private long singleChoiceAssessment(int passing, int attempts) throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Quiz", 30, passing, attempts, null));
        addQuestion(tokenOne(), id, questionJson("SINGLE_CHOICE", "Capital of France?", "[\"Paris\",\"Rome\"]", "[\"Paris\"]", 5, 0));
        publish(id);
        return id;
    }

    // ------------------------------------------------------------- authoring

    @Test
    void trainerCreatesAndListsAssessment() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Quiz one", 20, 5, 2, null));
        mockMvc.perform(get(trainerBase() + "/" + id).header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.totalMarks").value(0))
                .andExpect(jsonPath("$.maxAttempts").value(2));
        mockMvc.perform(get(trainerBase()).header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void trainerCannotManageAnotherTrainersAssessment() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Mine", 20, 5, 1, null));
        mockMvc.perform(get(trainerBase() + "/" + id).header("Authorization", tokenTwo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(trainerBase() + "/" + id + "/questions").header("Authorization", tokenTwo())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(questionJson("TRUE_FALSE", "Sky is blue", "[]", "[\"True\"]", 1, 0)))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentCannotUseTrainerAssessmentApis() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Quiz", 20, 5, 1, null));
        mockMvc.perform(get(trainerBase()).header("Authorization", tokenStudentOne()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(trainerBase() + "/" + id + "/results").header("Authorization", tokenStudentOne()))
                .andExpect(status().isForbidden());
    }

    @Test
    void questionValidationRejectsInvalidData() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Quiz", 20, 5, 1, null));
        // Single choice needs at least two options.
        mockMvc.perform(post(trainerBase() + "/" + id + "/questions").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(questionJson("SINGLE_CHOICE", "Q", "[\"Only\"]", "[\"Only\"]", 1, 0)))
                .andExpect(status().isBadRequest());
        // Answer key must be one of the options.
        mockMvc.perform(post(trainerBase() + "/" + id + "/questions").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(questionJson("SINGLE_CHOICE", "Q", "[\"A\",\"B\"]", "[\"C\"]", 1, 0)))
                .andExpect(status().isBadRequest());
        // Marks must be positive.
        mockMvc.perform(post(trainerBase() + "/" + id + "/questions").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(questionJson("TRUE_FALSE", "Q", "[]", "[\"True\"]", 0, 0)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void publishRequiresQuestionsAndConsistentMarks() throws Exception {
        long empty = createAssessment(tokenOne(), assessmentJson("Empty", 20, 5, 1, null));
        mockMvc.perform(patch(trainerBase() + "/" + empty + "/publish").param("published", "true")
                        .header("Authorization", tokenOne()))
                .andExpect(status().isBadRequest());

        long tooHigh = createAssessment(tokenOne(), assessmentJson("Marks", 20, 10, 1, null));
        addQuestion(tokenOne(), tooHigh, questionJson("TRUE_FALSE", "Q", "[]", "[\"True\"]", 5, 0));
        mockMvc.perform(patch(trainerBase() + "/" + tooHigh + "/publish").param("published", "true")
                        .header("Authorization", tokenOne()))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------ visibility

    @Test
    void draftAssessmentIsHiddenFromStudents() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Draft", 20, 5, 1, null));
        mockMvc.perform(get(studentBase()).header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(studentBase() + "/" + id).header("Authorization", tokenStudentOne()))
                .andExpect(status().isNotFound());
    }

    @Test
    void publishedAssessmentIsVisibleToEnrolledStudentOnly() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        mockMvc.perform(get(studentBase()).header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get(studentBase()).header("Authorization", tokenStudentTwo()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(studentBase()))
                .andExpect(status().isUnauthorized());
        assertTrue(id > 0);
    }

    // -------------------------------------------------------------- attempts

    @Test
    void attemptHasServerDeadlineAndNoAnswerKey() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        long attemptId = startAttempt(tokenStudentOne(), id);
        mockMvc.perform(get(studentBase() + "/" + id + "/attempts/" + attemptId)
                        .header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.deadlineAt").exists())
                .andExpect(jsonPath("$.questions[0].prompt").value("Capital of France?"))
                .andExpect(jsonPath("$.questions[0].correctAnswer").doesNotExist())
                .andExpect(jsonPath("$.questions[0].explanation").doesNotExist());
    }

    @Test
    void restartingResumesTheInProgressAttempt() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        long first = startAttempt(tokenStudentOne(), id);
        long second = startAttempt(tokenStudentOne(), id);
        org.junit.jupiter.api.Assertions.assertEquals(first, second);
    }

    @Test
    void cannotAccessAnotherStudentsAttempt() throws Exception {
        enroll(studentTwo);
        long id = singleChoiceAssessment(5, 1);
        long attemptId = startAttempt(tokenStudentOne(), id);
        mockMvc.perform(get(studentBase() + "/" + id + "/attempts/" + attemptId)
                        .header("Authorization", tokenStudentTwo()))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------- grading

    @Test
    void correctSingleChoiceIsAutoGraded() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        long attemptId = startAttempt(tokenStudentOne(), id);
        long questionId = objectMapper.readTree(mockMvc.perform(get(studentBase() + "/" + id + "/attempts/" + attemptId)
                        .header("Authorization", tokenStudentOne()))
                .andReturn().getResponse().getContentAsString())
                .get("questions").get(0).get("id").asLong();
        saveAnswer(tokenStudentOne(), id, attemptId, questionId,
                "{\"questionId\":" + questionId + ",\"selectedOptions\":[\"Paris\"]}");
        JsonNode result = submit(tokenStudentOne(), id, attemptId);
        org.junit.jupiter.api.Assertions.assertEquals(5, result.get("score").asInt());
        org.junit.jupiter.api.Assertions.assertEquals(100, result.get("percentage").asInt());
        org.junit.jupiter.api.Assertions.assertTrue(result.get("passed").asBoolean());
        org.junit.jupiter.api.Assertions.assertEquals("AUTO_GRADED", result.get("gradingStatus").asText());
    }

    @Test
    void wrongAnswerAppliesConfiguredNegativeMarks() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Negative", 20, 1, 1, null));
        long questionId = addQuestion(tokenOne(), id,
                questionJson("SINGLE_CHOICE", "Pick A", "[\"A\",\"B\"]", "[\"A\"]", 4, 2));
        publish(id);
        long attemptId = startAttempt(tokenStudentOne(), id);
        saveAnswer(tokenStudentOne(), id, attemptId, questionId,
                "{\"questionId\":" + questionId + ",\"selectedOptions\":[\"B\"]}");
        JsonNode result = submit(tokenStudentOne(), id, attemptId);
        org.junit.jupiter.api.Assertions.assertEquals(-2, result.get("score").asInt());
        org.junit.jupiter.api.Assertions.assertEquals(0, result.get("percentage").asInt());
        org.junit.jupiter.api.Assertions.assertFalse(result.get("passed").asBoolean());
    }

    @Test
    void multipleSelectRequiresTheExactSet() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Multi", 20, 1, 1, null));
        long questionId = addQuestion(tokenOne(), id, questionJson("MULTIPLE_SELECT", "Pick both",
                "[\"A\",\"B\",\"C\"]", "[\"A\",\"B\"]", 4, 0));
        publish(id);
        long attemptId = startAttempt(tokenStudentOne(), id);
        saveAnswer(tokenStudentOne(), id, attemptId, questionId,
                "{\"questionId\":" + questionId + ",\"selectedOptions\":[\"A\",\"B\"]}");
        org.junit.jupiter.api.Assertions.assertEquals(4, submit(tokenStudentOne(), id, attemptId).get("score").asInt());
    }

    @Test
    void fillBlankUsesNormalizedAcceptedAnswers() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Blank", 20, 1, 1, null));
        long questionId = addQuestion(tokenOne(), id,
                questionJson("FILL_BLANK", "Framework name?", "[]", "[\"Spring Boot\"]", 2, 0));
        publish(id);
        long attemptId = startAttempt(tokenStudentOne(), id);
        saveAnswer(tokenStudentOne(), id, attemptId, questionId,
                "{\"questionId\":" + questionId + ",\"answerText\":\"  spring   BOOT \"}");
        org.junit.jupiter.api.Assertions.assertEquals(2, submit(tokenStudentOne(), id, attemptId).get("score").asInt());
    }

    @Test
    void shortAnswerNeedsManualGrading() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Manual", 20, 1, 1, null));
        long questionId = addQuestion(tokenOne(), id,
                questionJson("SHORT_ANSWER", "Explain JVM", "[]", "[]", 6, 0));
        publish(id);
        long attemptId = startAttempt(tokenStudentOne(), id);
        saveAnswer(tokenStudentOne(), id, attemptId, questionId,
                "{\"questionId\":" + questionId + ",\"answerText\":\"It runs bytecode\"}");
        JsonNode submitted = submit(tokenStudentOne(), id, attemptId);
        org.junit.jupiter.api.Assertions.assertEquals("SUBMITTED", submitted.get("status").asText());
        org.junit.jupiter.api.Assertions.assertEquals("PENDING_MANUAL", submitted.get("gradingStatus").asText());

        mockMvc.perform(post(trainerBase() + "/" + id + "/attempts/" + attemptId + "/answers/" + questionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marksAwarded\":5,\"feedback\":\"Good\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gradingStatus").value("MANUALLY_GRADED"));
        AssessmentAttempt graded = attemptRepository.findById(attemptId).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals("GRADED", graded.getStatus().name());
        org.junit.jupiter.api.Assertions.assertEquals(5, graded.getScore());
    }

    @Test
    void manualMarksCannotExceedQuestionMarks() throws Exception {
        long id = createAssessment(tokenOne(), assessmentJson("Manual", 20, 1, 1, null));
        long questionId = addQuestion(tokenOne(), id, questionJson("SHORT_ANSWER", "Explain", "[]", "[]", 3, 0));
        publish(id);
        long attemptId = startAttempt(tokenStudentOne(), id);
        saveAnswer(tokenStudentOne(), id, attemptId, questionId,
                "{\"questionId\":" + questionId + ",\"answerText\":\"Answer\"}");
        submit(tokenStudentOne(), id, attemptId);
        mockMvc.perform(post(trainerBase() + "/" + id + "/attempts/" + attemptId + "/answers/" + questionId + "/grade")
                        .header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"marksAwarded\":4}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void doubleSubmissionIsIdempotent() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        long attemptId = startAttempt(tokenStudentOne(), id);
        JsonNode first = submit(tokenStudentOne(), id, attemptId);
        JsonNode second = submit(tokenStudentOne(), id, attemptId);
        org.junit.jupiter.api.Assertions.assertEquals(first.get("attemptId").asLong(), second.get("attemptId").asLong());
        org.junit.jupiter.api.Assertions.assertEquals(first.get("status").asText(), second.get("status").asText());
    }

    @Test
    void attemptLimitIsEnforced() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        long attemptId = startAttempt(tokenStudentOne(), id);
        submit(tokenStudentOne(), id, attemptId);
        mockMvc.perform(post(studentBase() + "/" + id + "/attempts").header("Authorization", tokenStudentOne()))
                .andExpect(status().isConflict());
    }

    @Test
    void expiredAttemptIsAutoSubmittedAndRejectsFurtherAnswers() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        long attemptId = startAttempt(tokenStudentOne(), id);
        AssessmentAttempt attempt = attemptRepository.findById(attemptId).orElseThrow();
        attempt.setDeadlineAt(LocalDateTime.now().minusMinutes(1));
        attemptRepository.save(attempt);

        mockMvc.perform(get(studentBase() + "/" + id + "/attempts/" + attemptId)
                        .header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTO_SUBMITTED"));

        JsonNode question = objectMapper.readTree(mockMvc.perform(
                        get(studentBase() + "/" + id + "/attempts/" + attemptId)
                                .header("Authorization", tokenStudentOne()))
                .andReturn().getResponse().getContentAsString()).get("questions").get(0);
        mockMvc.perform(put(studentBase() + "/" + id + "/attempts/" + attemptId + "/answers")
                        .header("Authorization", tokenStudentOne()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":" + question.get("id").asLong() + ",\"selectedOptions\":[\"Paris\"]}"))
                .andExpect(status().isConflict());
    }

    @Test
    void resultsRespectVisibilityConfiguration() throws Exception {
        long hidden = createAssessment(tokenOne(), assessmentJson("Hidden", 20, 1, 1, "NEVER"));
        long hiddenQuestion = addQuestion(tokenOne(), hidden,
                questionJson("TRUE_FALSE", "Q", "[]", "[\"True\"]", 1, 0));
        publish(hidden);
        long hiddenAttempt = startAttempt(tokenStudentOne(), hidden);
        saveAnswer(tokenStudentOne(), hidden, hiddenAttempt, hiddenQuestion,
                "{\"questionId\":" + hiddenQuestion + ",\"selectedOptions\":[\"True\"]}");
        submit(tokenStudentOne(), hidden, hiddenAttempt);
        mockMvc.perform(get(studentBase() + "/" + hidden + "/results").header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].resultsVisible").value(false))
                .andExpect(jsonPath("$[0].answers.length()").value(0));

        long visible = singleChoiceAssessment(5, 1);
        long visibleAttempt = startAttempt(tokenStudentOne(), visible);
        submit(tokenStudentOne(), visible, visibleAttempt);
        mockMvc.perform(get(studentBase() + "/" + visible + "/results").header("Authorization", tokenStudentOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].resultsVisible").value(true))
                .andExpect(jsonPath("$[0].answers[0].correctAnswer[0]").value("Paris"));
    }

    @Test
    void questionsCannotChangeAfterAttemptsExist() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        startAttempt(tokenStudentOne(), id);
        mockMvc.perform(post(trainerBase() + "/" + id + "/questions").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(questionJson("TRUE_FALSE", "New", "[]", "[\"True\"]", 1, 0)))
                .andExpect(status().isConflict());
    }

    @Test
    void trainerResultsDeriveFromRealAttempts() throws Exception {
        long id = singleChoiceAssessment(5, 1);
        long attemptId = startAttempt(tokenStudentOne(), id);
        submit(tokenStudentOne(), id, attemptId);
        mockMvc.perform(get(trainerBase() + "/" + id + "/results").header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(1))
                .andExpect(jsonPath("$.questionStats.length()").value(1));
    }
}
