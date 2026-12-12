package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ownership and authorization coverage for trainer course management.
 * Legacy courses without an owner stay admin-managed; trainers only reach their own.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:trainercourseownership;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=trainer-course-ownership-test-secret-key-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=trainer-course-ownership-hmac-secret-32b"
})
class TrainerCourseOwnershipIntegrationTest {

    private static final String COURSES = "/api/trainer/courses";

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private JwtUtil jwtUtil;

    private String trainerOne;
    private String trainerTwo;
    private String student;

    @BeforeEach
    void setUp() {
        trainerOne = userWithRole("TRAINER");
        trainerTwo = userWithRole("TRAINER");
        student = userWithRole("STUDENT");
    }

    private String userWithRole(String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(Role.builder().name(roleName).build()));
        String username = roleName.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.save(User.builder()
                .username(username)
                .email(username + "@test.dev")
                .passwordHash("not-used-in-tests")
                .role(role)
                .build());
        return username;
    }

    private String auth(String username, String role) {
        return "Bearer " + jwtUtil.generateToken(username, role);
    }

    private String slug() {
        return "course-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String courseJson(String slug, String title) {
        return """
                {
                  "slug": "%s",
                  "title": "%s",
                  "shortDescription": "Short description",
                  "detailedDescription": "Detailed description",
                  "category": "Java",
                  "difficulty": "BEGINNER",
                  "level": "Beginner",
                  "courseType": "FREE",
                  "published": false
                }
                """.formatted(slug, title);
    }

    private void createAs(String username, String role, String slug) throws Exception {
        mockMvc.perform(post(COURSES).header("Authorization", auth(username, role))
                        .contentType(MediaType.APPLICATION_JSON).content(courseJson(slug, "Trainer course")))
                .andExpect(status().isOk());
    }

    private Course legacyCourse() {
        String slug = slug();
        return courseRepository.save(Course.builder()
                .slug(slug)
                .title("Legacy course")
                .shortDescription("Legacy")
                .detailedDescription("Legacy")
                .category("Java")
                .difficulty("BEGINNER")
                .level("Beginner")
                .owner(null)
                .build());
    }

    @Test
    void trainerCanCreateAndListOwnCourse() throws Exception {
        String slug = slug();
        String token = auth(trainerOne, "TRAINER");

        mockMvc.perform(post(COURSES).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(courseJson(slug, "Owned course")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value(trainerOne))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        mockMvc.perform(get(COURSES).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].slug").value(slug));

        mockMvc.perform(get(COURSES + "/" + slug).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value(trainerOne));
    }

    @Test
    void trainerCannotReadAnotherTrainersCourse() throws Exception {
        String slug = slug();
        createAs(trainerOne, "TRAINER", slug);
        mockMvc.perform(get(COURSES + "/" + slug).header("Authorization", auth(trainerTwo, "TRAINER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void trainerCannotUpdateAnotherTrainersCourse() throws Exception {
        String slug = slug();
        createAs(trainerOne, "TRAINER", slug);
        mockMvc.perform(put(COURSES + "/" + slug).header("Authorization", auth(trainerTwo, "TRAINER"))
                        .contentType(MediaType.APPLICATION_JSON).content(courseJson(slug, "Hijacked")))
                .andExpect(status().isForbidden());
        assertEquals("Trainer course", courseRepository.findBySlug(slug).orElseThrow().getTitle());
    }

    @Test
    void trainerCannotPublishAnotherTrainersCourse() throws Exception {
        String slug = slug();
        createAs(trainerOne, "TRAINER", slug);
        mockMvc.perform(patch(COURSES + "/" + slug + "/publish").param("published", "true")
                        .header("Authorization", auth(trainerTwo, "TRAINER")))
                .andExpect(status().isForbidden());
        assertEquals(Boolean.FALSE, courseRepository.findBySlug(slug).orElseThrow().getPublished());
    }

    @Test
    void trainerCannotArchiveOrDeleteAnotherTrainersCourse() throws Exception {
        String slug = slug();
        createAs(trainerOne, "TRAINER", slug);
        String other = auth(trainerTwo, "TRAINER");

        mockMvc.perform(patch(COURSES + "/" + slug + "/archive").param("archived", "true")
                        .header("Authorization", other))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(COURSES + "/" + slug).header("Authorization", other))
                .andExpect(status().isForbidden());

        assertTrue(courseRepository.findBySlug(slug).isPresent());
    }

    @Test
    void studentCannotAccessTrainerCourseEndpoints() throws Exception {
        String token = auth(student, "STUDENT");
        mockMvc.perform(get(COURSES).header("Authorization", token)).andExpect(status().isForbidden());
        mockMvc.perform(post(COURSES).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(courseJson(slug(), "Student course")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRetainsManagementAccessToAnyCourse() throws Exception {
        String slug = slug();
        createAs(trainerOne, "TRAINER", slug);
        String admin = userWithRole("ADMIN");
        String adminToken = auth(admin, "ADMIN");

        mockMvc.perform(get(COURSES + "/" + slug).header("Authorization", adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(put(COURSES + "/" + slug).header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(courseJson(slug, "Admin updated")))
                .andExpect(status().isOk());
        mockMvc.perform(patch(COURSES + "/" + slug + "/publish").param("published", "true")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void legacyCourseWithoutOwnerIsAdminOnly() throws Exception {
        Course legacy = legacyCourse();
        mockMvc.perform(get(COURSES + "/" + legacy.getSlug())
                        .header("Authorization", auth(trainerOne, "TRAINER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(COURSES + "/" + legacy.getSlug())
                        .header("Authorization", auth(userWithRole("ADMIN"), "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").doesNotExist());
    }

    @Test
    void clientSuppliedOwnerIdsCannotOverrideAuthenticatedOwnership() throws Exception {
        String slug = slug();
        User other = userRepository.findByUsername(trainerTwo).orElseThrow();
        mockMvc.perform(post(COURSES)
                        .param("ownerId", String.valueOf(other.getId()))
                        .param("trainerId", String.valueOf(other.getId()))
                        .header("Authorization", auth(trainerOne, "TRAINER"))
                        .contentType(MediaType.APPLICATION_JSON).content(courseJson(slug, "Owned by principal")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value(trainerOne));
        User owner = userRepository.findByUsername(trainerOne).orElseThrow();
        assertEquals(owner.getId(), courseRepository.findBySlug(slug).orElseThrow().getOwner().getId());
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get(COURSES)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(COURSES).contentType(MediaType.APPLICATION_JSON)
                        .content(courseJson(slug(), "Anonymous course")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deletePerformsASoftDeleteSoLearningRecordsSurvive() throws Exception {
        String slug = slug();
        createAs(trainerOne, "TRAINER", slug);
        mockMvc.perform(delete(COURSES + "/" + slug).header("Authorization", auth(trainerOne, "TRAINER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true))
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        assertTrue(courseRepository.findBySlug(slug).isPresent());
    }

    @Test
    void publishIsBlockedWhileArchived() throws Exception {
        String slug = slug();
        createAs(trainerOne, "TRAINER", slug);
        String token = auth(trainerOne, "TRAINER");
        mockMvc.perform(patch(COURSES + "/" + slug + "/archive").param("archived", "true")
                        .header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(patch(COURSES + "/" + slug + "/publish").param("published", "true")
                        .header("Authorization", token))
                .andExpect(status().isBadRequest());
    }
}
