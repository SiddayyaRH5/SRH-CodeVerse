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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Curriculum builder coverage: ownership, module/lesson lifecycle, transactional
 * reordering and protection of student learning records.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:trainercurriculum;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=trainer-curriculum-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=trainer-curriculum-hmac-secret-at-least-32b"
})
class TrainerCurriculumIntegrationTest {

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
    private String student;
    private String admin;

    @BeforeEach
    void setUp() {
        trainerOne = userWithRole("TRAINER");
        trainerTwo = userWithRole("TRAINER");
        student = userWithRole("STUDENT");
        admin = userWithRole("ADMIN");
    }

    private String userWithRole(String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(Role.builder().name(roleName).build()));
        String username = roleName.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder()
                .username(username).email(username + "@test.dev")
                .passwordHash("not-used-in-tests").role(role).build());
        return username;
    }

    private String auth(String username, String role) {
        return "Bearer " + jwtUtil.generateToken(username, role);
    }

    private String tokenOne() { return auth(trainerOne, "TRAINER"); }
    private String tokenTwo() { return auth(trainerTwo, "TRAINER"); }
    private String tokenAdmin() { return auth(admin, "ADMIN"); }
    private String tokenStudent() { return auth(student, "STUDENT"); }

    private String slug() { return "curriculum-" + UUID.randomUUID().toString().substring(0, 8); }

    private String base(String slug) { return "/api/trainer/courses/" + slug + "/curriculum"; }

    private String createCourse(String username, String role) throws Exception {
        String slug = slug();
        mockMvc.perform(post("/api/trainer/courses").header("Authorization", auth(username, role))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"slug":"%s","title":"Curriculum course","shortDescription":"Short",
                                 "detailedDescription":"Detailed","category":"Java","courseType":"FREE","published":false}
                                """.formatted(slug)))
                .andExpect(status().isOk());
        return slug;
    }

    private long createModule(String token, String slug, String title) throws Exception {
        String body = mockMvc.perform(post(base(slug) + "/modules").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"description\":\"Module description\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private long createLesson(String token, String slug, long moduleId, String title) throws Exception {
        String body = mockMvc.perform(post(base(slug) + "/lessons").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"moduleId":%d,"title":"%s","description":"Lesson description",
                                 "lessonContent":"Content","estimatedMinutes":15}
                                """.formatted(moduleId, title)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private JsonNode curriculum(String token, String slug) throws Exception {
        String body = mockMvc.perform(get(base(slug)).header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private JsonNode module(JsonNode curriculum, long moduleId) {
        for (JsonNode module : curriculum.get("modules")) {
            if (module.get("id").asLong() == moduleId) return module;
        }
        return null;
    }

    // ------------------------------------------------------------ ownership

    @Test
    void trainerCanViewOwnCurriculum() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        JsonNode curriculum = curriculum(tokenOne(), slug);
        assertEquals(0, curriculum.get("modules").size());
        assertEquals(slug, curriculum.get("courseSlug").asText());
    }

    @Test
    void trainerCannotViewAnotherTrainersCurriculum() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug)).header("Authorization", tokenTwo()))
                .andExpect(status().isForbidden());
    }

    @Test
    void trainerCannotCreateLessonsInAnotherTrainersCourse() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleId = createModule(tokenOne(), slug, "Module A");
        mockMvc.perform(post(base(slug) + "/lessons").header("Authorization", tokenTwo())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleId\":" + moduleId + ",\"title\":\"Hijack\",\"description\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void trainerCannotEditOrDeleteAnotherTrainersLesson() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleId = createModule(tokenOne(), slug, "Module A");
        long lessonId = createLesson(tokenOne(), slug, moduleId, "Lesson A");

        mockMvc.perform(put(base(slug) + "/lessons/" + lessonId).header("Authorization", tokenTwo())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleId\":" + moduleId + ",\"title\":\"Changed\",\"description\":\"x\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(base(slug) + "/lessons/" + lessonId).header("Authorization", tokenTwo()))
                .andExpect(status().isForbidden());
        assertTrue(lessonRepository.findById(lessonId).isPresent());
        assertEquals("Lesson A", lessonRepository.findById(lessonId).orElseThrow().getTitle());
    }

    @Test
    void studentCannotUseTrainerCurriculumApis() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug)).header("Authorization", tokenStudent()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(base(slug) + "/modules").header("Authorization", tokenStudent())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Student module\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRetainsAccess() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(get(base(slug)).header("Authorization", tokenAdmin()))
                .andExpect(status().isOk());
        mockMvc.perform(post(base(slug) + "/modules").header("Authorization", tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Admin module\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void legacyOwnerNullCourseIsAdminOnlyAndMaterializesModules() throws Exception {
        String slug = slug();
        Course legacy = courseRepository.save(Course.builder()
                .slug(slug).title("Legacy").shortDescription("Legacy").detailedDescription("Legacy")
                .category("Java").difficulty("BEGINNER").level("Beginner").owner(null).build());
        lessonRepository.save(CourseLesson.builder()
                .course(legacy).moduleName("Legacy module").moduleOrder(0).lessonOrder(0)
                .title("Legacy lesson").description("Legacy lesson").build());

        mockMvc.perform(get(base(slug)).header("Authorization", tokenOne()))
                .andExpect(status().isForbidden());

        JsonNode curriculum = curriculum(tokenAdmin(), slug);
        assertEquals(1, curriculum.get("modules").size());
        assertEquals("Legacy module", curriculum.get("modules").get(0).get("title").asText());
        assertEquals(1, curriculum.get("modules").get(0).get("lessonCount").asInt());
        assertNotNull(lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(legacy).get(0).getModule());
    }

    // -------------------------------------------------------------- modules

    @Test
    void createAndUpdateModule() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleId = createModule(tokenOne(), slug, "Module A");

        mockMvc.perform(put(base(slug) + "/modules/" + moduleId).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Renamed module\",\"description\":\"New description\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed module"));

        JsonNode curriculum = curriculum(tokenOne(), slug);
        assertEquals("Renamed module", module(curriculum, moduleId).get("title").asText());
    }

    @Test
    void deleteEmptyModule() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleId = createModule(tokenOne(), slug, "Module A");
        mockMvc.perform(delete(base(slug) + "/modules/" + moduleId).header("Authorization", tokenOne()))
                .andExpect(status().isNoContent());
        assertEquals(0, curriculum(tokenOne(), slug).get("modules").size());
    }

    @Test
    void rejectDeletionOfNonEmptyModule() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleId = createModule(tokenOne(), slug, "Module A");
        createLesson(tokenOne(), slug, moduleId, "Lesson A");
        mockMvc.perform(delete(base(slug) + "/modules/" + moduleId).header("Authorization", tokenOne()))
                .andExpect(status().isConflict());
        assertEquals(1, curriculum(tokenOne(), slug).get("modules").size());
    }

    @Test
    void rejectInvalidModuleName() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        mockMvc.perform(post(base(slug) + "/modules").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void modulesAreOrderedSequentially() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        createModule(tokenOne(), slug, "First");
        createModule(tokenOne(), slug, "Second");
        JsonNode modules = curriculum(tokenOne(), slug).get("modules");
        assertEquals(0, modules.get(0).get("order").asInt());
        assertEquals(1, modules.get(1).get("order").asInt());
    }

    // -------------------------------------------------------------- lessons

    @Test
    void createAndUpdateLesson() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleId = createModule(tokenOne(), slug, "Module A");
        long lessonId = createLesson(tokenOne(), slug, moduleId, "Lesson A");

        mockMvc.perform(put(base(slug) + "/lessons/" + lessonId).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"moduleId":%d,"title":"Updated lesson","description":"Updated description",
                                 "videoUrl":"https://video.test/lesson","estimatedMinutes":20}
                                """.formatted(moduleId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated lesson"))
                .andExpect(jsonPath("$.type").value("VIDEO"));

        JsonNode lesson = module(curriculum(tokenOne(), slug), moduleId).get("lessons").get(0);
        assertEquals("Updated lesson", lesson.get("title").asText());
        assertEquals(20, lesson.get("estimatedMinutes").asInt());
    }

    @Test
    void deleteLessonWithoutProgress() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleId = createModule(tokenOne(), slug, "Module A");
        long lessonId = createLesson(tokenOne(), slug, moduleId, "Lesson A");
        mockMvc.perform(delete(base(slug) + "/lessons/" + lessonId).header("Authorization", tokenOne()))
                .andExpect(status().isNoContent());
        assertTrue(lessonRepository.findById(lessonId).isEmpty());
        assertEquals(0, module(curriculum(tokenOne(), slug), moduleId).get("lessonCount").asInt());
    }

    @Test
    void blockDestructiveDeletionWhenProgressExists() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleId = createModule(tokenOne(), slug, "Module A");
        long lessonId = createLesson(tokenOne(), slug, moduleId, "Lesson A");
        Course course = courseRepository.findBySlug(slug).orElseThrow();
        User studentUser = userRepository.findByUsername(student).orElseThrow();
        progressRepository.save(CourseProgress.builder()
                .user(studentUser).course(course)
                .completedLessonIds(String.valueOf(lessonId)).xpEarned(10).build());

        mockMvc.perform(delete(base(slug) + "/lessons/" + lessonId).header("Authorization", tokenOne()))
                .andExpect(status().isConflict());

        assertTrue(lessonRepository.findById(lessonId).isPresent());
        assertEquals(1, progressRepository.findByCourse(course).size());
        assertTrue(progressRepository.findByCourse(course).get(0)
                .getCompletedLessonIds().contains(String.valueOf(lessonId)));
    }

    @Test
    void moveLessonBetweenModules() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleA = createModule(tokenOne(), slug, "Module A");
        long moduleB = createModule(tokenOne(), slug, "Module B");
        long lessonId = createLesson(tokenOne(), slug, moduleA, "Lesson A");

        mockMvc.perform(put(base(slug) + "/lessons/" + lessonId).header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleId\":" + moduleB + ",\"title\":\"Lesson A\",\"description\":\"Moved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moduleId").value(moduleB));

        JsonNode curriculum = curriculum(tokenOne(), slug);
        assertEquals(0, module(curriculum, moduleA).get("lessonCount").asInt());
        assertEquals(1, module(curriculum, moduleB).get("lessonCount").asInt());
    }

    @Test
    void rejectLessonModuleFromAnotherCourse() throws Exception {
        String slugOne = createCourse(trainerOne, "TRAINER");
        String slugTwo = createCourse(trainerOne, "TRAINER");
        long foreignModule = createModule(tokenOne(), slugTwo, "Other course module");

        mockMvc.perform(post(base(slugOne) + "/lessons").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleId\":" + foreignModule + ",\"title\":\"X\",\"description\":\"Y\"}"))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------- reorder

    @Test
    void reorderModulesAndLessons() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleA = createModule(tokenOne(), slug, "Module A");
        long moduleB = createModule(tokenOne(), slug, "Module B");
        long lessonA1 = createLesson(tokenOne(), slug, moduleA, "A1");
        long lessonA2 = createLesson(tokenOne(), slug, moduleA, "A2");
        long lessonB1 = createLesson(tokenOne(), slug, moduleB, "B1");

        String payload = """
                {"moduleIds":[%d,%d],"lessons":[
                  {"moduleId":%d,"lessonIds":[%d,%d]},
                  {"moduleId":%d,"lessonIds":[%d]}]}
                """.formatted(moduleB, moduleA, moduleB, lessonA1, lessonB1, moduleA, lessonA2);

        mockMvc.perform(put(base(slug) + "/reorder").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk());

        JsonNode curriculum = curriculum(tokenOne(), slug);
        assertEquals(moduleB, curriculum.get("modules").get(0).get("id").asLong());
        assertEquals(0, curriculum.get("modules").get(0).get("order").asInt());
        assertEquals(moduleA, curriculum.get("modules").get(1).get("id").asLong());
        assertEquals(1, curriculum.get("modules").get(1).get("order").asInt());
        assertEquals(2, curriculum.get("modules").get(0).get("lessonCount").asInt());
        assertEquals(1, curriculum.get("modules").get(1).get("lessonCount").asInt());
        assertEquals(lessonA1, curriculum.get("modules").get(0).get("lessons").get(0).get("id").asLong());
        assertEquals(0, curriculum.get("modules").get(0).get("lessons").get(0).get("order").asInt());
        assertEquals(1, curriculum.get("modules").get(0).get("lessons").get(1).get("order").asInt());
    }

    @Test
    void reorderRejectsDuplicateIds() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleA = createModule(tokenOne(), slug, "Module A");
        createLesson(tokenOne(), slug, moduleA, "A1");

        mockMvc.perform(put(base(slug) + "/reorder").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleIds\":[" + moduleA + "," + moduleA + "],\"lessons\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reorderRejectsForeignCourseIds() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        String otherSlug = createCourse(trainerOne, "TRAINER");
        long moduleA = createModule(tokenOne(), slug, "Module A");
        long foreignModule = createModule(tokenOne(), otherSlug, "Foreign module");

        mockMvc.perform(put(base(slug) + "/reorder").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleIds\":[" + foreignModule + "],\"lessons\":[{\"moduleId\":"
                                + foreignModule + ",\"lessonIds\":[]}]}"))
                .andExpect(status().isBadRequest());
        assertEquals(moduleA, curriculum(tokenOne(), slug).get("modules").get(0).get("id").asLong());
    }

    @Test
    void failedReorderKeepsThePreviousOrder() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleA = createModule(tokenOne(), slug, "Module A");
        long moduleB = createModule(tokenOne(), slug, "Module B");
        createLesson(tokenOne(), slug, moduleA, "A1");

        // Omits the existing lesson: the reorder must fail without touching ordering.
        mockMvc.perform(put(base(slug) + "/reorder").header("Authorization", tokenOne())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleIds\":[" + moduleB + "," + moduleA + "],\"lessons\":[{\"moduleId\":"
                                + moduleB + ",\"lessonIds\":[]},{\"moduleId\":" + moduleA + ",\"lessonIds\":[]}]}"))
                .andExpect(status().isBadRequest());

        JsonNode curriculum = curriculum(tokenOne(), slug);
        assertEquals(moduleA, curriculum.get("modules").get(0).get("id").asLong());
        assertEquals(0, curriculum.get("modules").get(0).get("order").asInt());
        assertEquals(moduleB, curriculum.get("modules").get(1).get("id").asLong());
        assertEquals(1, curriculum.get("modules").get(1).get("order").asInt());
    }

    @Test
    void noDuplicatePositionsAfterRepeatedReorders() throws Exception {
        String slug = createCourse(trainerOne, "TRAINER");
        long moduleA = createModule(tokenOne(), slug, "Module A");
        long moduleB = createModule(tokenOne(), slug, "Module B");
        long lessonA = createLesson(tokenOne(), slug, moduleA, "A1");
        long lessonB = createLesson(tokenOne(), slug, moduleB, "B1");

        for (int round = 0; round < 3; round++) {
            boolean swap = round % 2 == 0;
            long first = swap ? moduleB : moduleA;
            long second = swap ? moduleA : moduleB;
            String payload = """
                    {"moduleIds":[%d,%d],"lessons":[
                      {"moduleId":%d,"lessonIds":[]},
                      {"moduleId":%d,"lessonIds":[%d,%d]}]}
                    """.formatted(first, second, first, second, lessonA, lessonB);
            mockMvc.perform(put(base(slug) + "/reorder").header("Authorization", tokenOne())
                            .contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isOk());
            JsonNode modules = curriculum(tokenOne(), slug).get("modules");
            assertEquals(0, modules.get(0).get("order").asInt());
            assertEquals(1, modules.get(1).get("order").asInt());
            assertEquals(0, modules.get(1).get("lessons").get(0).get("order").asInt());
            assertEquals(1, modules.get(1).get("lessons").get(1).get("order").asInt());
        }
    }
}
