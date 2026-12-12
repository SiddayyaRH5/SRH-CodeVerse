package com.srhcodeverse.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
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

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase D: course-scoped student directory, enrollment, progress and CSV export.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:trainerstudents;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=trainer-students-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=trainer-students-hmac-secret-at-least-32b"
})
class TrainerCourseStudentIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseLessonRepository lessonRepository;
    @Autowired private CourseProgressRepository progressRepository;
    @Autowired private JwtUtil jwtUtil;

    private String trainerOne;
    private String trainerTwo;
    private String studentOne;
    private String studentTwo;
    private String studentThree;

    @BeforeEach
    void setUp() {
        trainerOne = userWithRole("TRAINER");
        trainerTwo = userWithRole("TRAINER");
        studentOne = userWithRole("STUDENT");
        studentTwo = userWithRole("STUDENT");
        studentThree = userWithRole("STUDENT");
    }

    // --------------------------------------------------------------- fixtures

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

    private String slug() { return "students-" + UUID.randomUUID().toString().substring(0, 8); }

    private String base(String slug) { return "/api/trainer/courses/" + slug + "/students"; }

    private String createCourse(String username, String role, String courseType, String price) throws Exception {
        String slug = slug();
        mockMvc.perform(post("/api/trainer/courses").header("Authorization", auth(username, role))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"slug":"%s","title":"Students course","shortDescription":"Short",
                                 "detailedDescription":"Detailed","category":"Java",
                                 "courseType":"%s","price":%s,"published":false}
                                """.formatted(slug, courseType, price)))
                .andExpect(status().isOk());
        return slug;
    }

    private String createCourse(String username, String role) throws Exception {
        return createCourse(username, role, "FREE", "0");
    }

    private Course course(String slug) {
        return courseRepository.findBySlug(slug).orElseThrow();
    }

    private CourseLesson addLesson(Course course, String moduleName, int moduleOrder, int lessonOrder, String title) {
        return lessonRepository.save(CourseLesson.builder()
                .course(course).moduleName(moduleName).moduleOrder(moduleOrder).lessonOrder(lessonOrder)
                .title(title).description("Lesson description").estimatedMinutes(10).build());
    }

    private CourseProgress enrollDirect(Course course, String username, String completedIds) {
        return progressRepository.save(CourseProgress.builder()
                .user(user(username)).course(course)
                .completedLessonIds(completedIds).xpEarned(completedIds == null || completedIds.isBlank() ? 0 : 10)
                .build());
    }

    private User user(String username) {
        return userRepository.findByUsername(username).orElseThrow();
    }

    private JsonNode progressJson(String token, String slug, Long studentId) throws Exception {
        String body = mockMvc.perform(get(base(slug) + "/" + studentId + "/progress")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    // -------------------------------------------------------- ownership

    @Test
    void trainerListsOwnCourseStudents() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug)).header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.stats.totalStudents").value(0));
    }

    @Test
    void trainerCannotAccessAnotherTrainersStudents() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug)).header("Authorization", tokenTwo()))
                .andExpect(status().isForbidden());
    }

    @Test
    void trainerCannotAccessAnotherTrainersStudentProgress() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        enrollDirect(course, studentOne, "");
        mockMvc.perform(get(base(slug) + "/" + user(studentOne).getId() + "/progress")
                        .header("Authorization", tokenTwo()))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentCannotAccessTrainerStudentApis() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug)).header("Authorization", auth(studentOne, "STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(base(slug) + "/export").header("Authorization", auth(studentOne, "STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminAccessRemainsValid() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        String admin = userWithRole("ADMIN");
        mockMvc.perform(get(base(slug)).header("Authorization", auth(admin, "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void legacyOwnerNullCourseIsAdminManaged() throws Exception {
        String slug = slug();
        courseRepository.save(Course.builder()
                .slug(slug).title("Legacy").shortDescription("Legacy").detailedDescription("Legacy")
                .category("Java").difficulty("BEGINNER").level("Beginner").owner(null).build());
        mockMvc.perform(get(base(slug)).header("Authorization", tokenOne()))
                .andExpect(status().isForbidden());
        String admin = userWithRole("ADMIN");
        mockMvc.perform(get(base(slug)).header("Authorization", auth(admin, "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void unauthenticatedAccessIsRejected() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug))).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------- enrollment

    @Test
    void trainerEnrollsExistingStudentByUsername() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        addLesson(course(slug), "Module 1", 0, 0, "Lesson 1");
        mockMvc.perform(post(base(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + studentOne + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(studentOne))
                .andExpect(jsonPath("$.status").value("NOT_STARTED"));
        assertTrue(progressRepository.findByUserAndCourse(user(studentOne), course(slug)).isPresent());
    }

    @Test
    void trainerEnrollsExistingStudentByEmail() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        String email = user(studentOne).getEmail();
        mockMvc.perform(post(base(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void duplicateEnrollmentIsRejected() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        String body = "{\"identifier\":\"" + studentOne + "\"}";
        mockMvc.perform(post(base(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mockMvc.perform(post(base(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        assertEquals(1, progressRepository.findByCourse(course(slug)).size());
    }

    @Test
    void invalidStudentsAreRejected() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(post(base(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"identifier\":\"missing_user\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(base(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"identifier\":\"" + trainerTwo + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void trainerCannotEnrollThemselves() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(post(base(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"identifier\":\"" + trainerOne + "\"}"))
                .andExpect(status().isBadRequest());
        assertEquals(0, progressRepository.findByCourse(course(slug)).size());
    }

    @Test
    void paidCourseEnrollmentRequiresPayment() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER", "PAID", "499");
        mockMvc.perform(post(base(slug)).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"identifier\":\"" + studentOne + "\"}"))
                .andExpect(status().isConflict());
        assertEquals(0, progressRepository.findByCourse(course(slug)).size());
    }

    @Test
    void unauthorizedEnrollmentIsRejected() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(post(base(slug)).header("Authorization", tokenTwo())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"identifier\":\"" + studentOne + "\"}"))
                .andExpect(status().isForbidden());
        assertEquals(0, progressRepository.findByCourse(course(slug)).size());
    }

    @Test
    void removeUnstartedEnrollment() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        enrollDirect(course, studentOne, "");
        mockMvc.perform(delete(base(slug) + "/" + user(studentOne).getId()).header("Authorization", tokenOne()))
                .andExpect(status().isNoContent());
        assertTrue(progressRepository.findByUserAndCourse(user(studentOne), course).isEmpty());
    }

    @Test
    void removalIsBlockedWhenProgressExists() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        CourseLesson lesson = addLesson(course, "Module 1", 0, 0, "Lesson 1");
        enrollDirect(course, studentOne, String.valueOf(lesson.getId()));

        mockMvc.perform(delete(base(slug) + "/" + user(studentOne).getId()).header("Authorization", tokenOne()))
                .andExpect(status().isConflict());
        assertTrue(progressRepository.findByUserAndCourse(user(studentOne), course).isPresent());
    }

    // --------------------------------------------------------- progress

    @Test
    void progressHandlesZeroPartialAndFullCompletion() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        CourseLesson first = addLesson(course, "Module 1", 0, 0, "Lesson 1");
        CourseLesson second = addLesson(course, "Module 1", 0, 1, "Lesson 2");
        CourseProgress progress = enrollDirect(course, studentOne, "");

        JsonNode empty = progressJson(tokenOne(), slug, user(studentOne).getId());
        assertEquals(0, empty.get("progress").get("progressPercent").asInt());
        assertEquals("NOT_STARTED", empty.get("progress").get("status").asText());

        progress.setCompletedLessonIds(String.valueOf(first.getId()));
        progressRepository.save(progress);
        JsonNode partial = progressJson(tokenOne(), slug, user(studentOne).getId());
        assertEquals(50, partial.get("progress").get("progressPercent").asInt());
        assertEquals("IN_PROGRESS", partial.get("progress").get("status").asText());

        progress.setCompletedLessonIds(first.getId() + "," + second.getId());
        progressRepository.save(progress);
        JsonNode full = progressJson(tokenOne(), slug, user(studentOne).getId());
        assertEquals(100, full.get("progress").get("progressPercent").asInt());
        assertEquals("COMPLETED", full.get("progress").get("status").asText());
        assertEquals(0, full.get("progress").get("remainingLessons").asInt());
    }

    @Test
    void progressWithEmptyCurriculumIsZero() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        enrollDirect(course(slug), studentOne, "1,2,3");
        JsonNode progress = progressJson(tokenOne(), slug, user(studentOne).getId());
        assertEquals(0, progress.get("progress").get("progressPercent").asInt());
        assertEquals("NO_CURRICULUM", progress.get("progress").get("status").asText());
    }

    @Test
    void nullCompletionDataIsHandled() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        addLesson(course, "Module 1", 0, 0, "Lesson 1");
        enrollDirect(course, studentOne, null);
        JsonNode progress = progressJson(tokenOne(), slug, user(studentOne).getId());
        assertEquals(0, progress.get("progress").get("progressPercent").asInt());
    }

    @Test
    void duplicateAndInvalidLessonIdsDoNotInflateProgress() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        CourseLesson lesson = addLesson(course, "Module 1", 0, 0, "Lesson 1");
        enrollDirect(course, studentOne, lesson.getId() + "," + lesson.getId() + ",999999,abc");
        JsonNode progress = progressJson(tokenOne(), slug, user(studentOne).getId());
        assertEquals(1, progress.get("progress").get("completedLessons").asInt());
        assertEquals(100, progress.get("progress").get("progressPercent").asInt());
    }

    @Test
    void moduleWiseProgressUsesRealRecords() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        CourseLesson moduleOneLesson = addLesson(course, "Module One", 0, 0, "Intro");
        addLesson(course, "Module Two", 1, 0, "Advanced");
        enrollDirect(course, studentOne, String.valueOf(moduleOneLesson.getId()));

        JsonNode modules = progressJson(tokenOne(), slug, user(studentOne).getId()).get("modules");
        assertEquals(2, modules.size());
        assertEquals("Module One", modules.get(0).get("moduleName").asText());
        assertTrue(modules.get(0).get("lessons").get(0).get("completed").asBoolean());
        assertEquals("Module Two", modules.get(1).get("moduleName").asText());
        assertEquals(false, modules.get(1).get("lessons").get(0).get("completed").asBoolean());
    }

    @Test
    void progressForUnenrolledStudentIsNotFound() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug) + "/" + user(studentTwo).getId() + "/progress")
                        .header("Authorization", tokenOne()))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------ pagination & search

    @Test
    void paginationReturnsCorrectPageAndTotal() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        enrollDirect(course, studentOne, "");
        enrollDirect(course, studentTwo, "");
        enrollDirect(course, studentThree, "");

        mockMvc.perform(get(base(slug)).param("page", "0").param("size", "2")
                        .header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.stats.totalStudents").value(3));

        mockMvc.perform(get(base(slug)).param("page", "1").param("size", "2")
                        .header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void searchMatchesUsernameAndEmail() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        enrollDirect(course, studentOne, "");
        enrollDirect(course, studentTwo, "");

        mockMvc.perform(get(base(slug)).param("search", studentOne.substring(0, 10))
                        .header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].username").value(studentOne));

        mockMvc.perform(get(base(slug)).param("search", user(studentTwo).getEmail())
                        .header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void statusFilterSelectsCompletedStudents() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        CourseLesson lesson = addLesson(course, "Module 1", 0, 0, "Lesson 1");
        enrollDirect(course, studentOne, String.valueOf(lesson.getId()));
        enrollDirect(course, studentTwo, "");

        mockMvc.perform(get(base(slug)).param("status", "COMPLETED").header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].username").value(studentOne));
    }

    @Test
    void invalidQueryParametersAreHandled() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug)).param("page", "-1").param("size", "999")
                        .header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50));
        mockMvc.perform(get(base(slug)).param("status", "BOGUS").header("Authorization", tokenOne()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(base(slug)).param("sort", "BOGUS").header("Authorization", tokenOne()))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------- export

    @Test
    void exportIsCourseScopedAndHasAHeader() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        CourseLesson lesson = addLesson(course, "Module 1", 0, 0, "Lesson 1");
        enrollDirect(course, studentOne, String.valueOf(lesson.getId()));
        String otherSlug = createCourse(trainerOne, "TRAINER");
        enrollDirect(course(otherSlug), studentTwo, "");

        String csv = mockMvc.perform(get(base(slug) + "/export").header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"course-" + slug + "-students.csv\""))
                .andReturn().getResponse().getContentAsString();

        assertTrue(csv.startsWith("Username,Email,CompletedLessons,TotalLessons,ProgressPercent,Status,LastProgressUpdate"));
        assertTrue(csv.contains(studentOne));
        assertTrue(!csv.contains(studentTwo));
        assertTrue(!csv.toLowerCase().contains("password"));
    }

    @Test
    void unauthorizedExportIsRejected() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug) + "/export").header("Authorization", tokenTwo()))
                .andExpect(status().isForbidden());
    }

    @Test
    void csvEscapesValuesAndNeutralizesFormulaInjection() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        Course course = course(slug);
        Role role = roleRepository.findByName("STUDENT").orElseThrow();
        User risky = userRepository.save(User.builder()
                .username("=SUM(1)")
                .email("a,b@example.test")
                .passwordHash("secret-hash")
                .role(role)
                .build());
        progressRepository.save(CourseProgress.builder()
                .user(risky).course(course).completedLessonIds("").xpEarned(0).build());

        String csv = mockMvc.perform(get(base(slug) + "/export").header("Authorization", tokenOne()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(csv.contains("'=SUM(1)"), "Formula must be prefixed and neutralized");
        assertTrue(csv.contains("\"a,b@example.test\""), "Comma values must be quoted");
        assertTrue(!csv.contains("secret-hash"));
        assertNotNull(risky.getId());
    }
}
