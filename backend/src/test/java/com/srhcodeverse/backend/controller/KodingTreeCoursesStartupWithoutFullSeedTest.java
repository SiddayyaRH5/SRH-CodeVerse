package com.srhcodeverse.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
import com.srhcodeverse.backend.repository.CourseProjectRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.service.KodingTreeCourseSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Production keeps the large JSON seed pass disabled. The additive imported
 * program seeder must still add the six programs without touching existing rows.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:kodingtreestartup;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=kodingtree-test-secret-key",
        "spring.security.oauth2.client.registration.google.client-id=test",
        "spring.security.oauth2.client.registration.google.client-secret=test",
        "spring.security.oauth2.client.registration.github.client-id=test",
        "spring.security.oauth2.client.registration.github.client-secret=test",
        "codeverse.content.seed-on-startup=false"
})
class KodingTreeCoursesStartupWithoutFullSeedTest {

    private static final List<String> IMPORTED_SLUGS = KodingTreeCourseSeeder.IMPORTED_SLUGS;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseLessonRepository lessonRepository;
    @Autowired private CourseProjectRepository projectRepository;
    @Autowired private KodingTreeCourseSeeder seeder;

    @Test
    void defaultStartupSeedsImportedProgramsWhilePreservingExistingLegacyCourseRows() throws Exception {
        Long legacyId = courseRepository.findBySlug("sql-mastery").orElseThrow().getId();
        long legacyLessons = lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(
                courseRepository.findBySlug("sql-mastery").orElseThrow()).size();

        for (String slug : IMPORTED_SLUGS) {
            Course course = courseRepository.findBySlug(slug).orElseThrow();
            assertFalse(lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course).isEmpty(), slug);
            assertEquals(course.getLessonCount(),
                    lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course).size(), slug);
        }
        assertEquals(legacyId, courseRepository.findBySlug("sql-mastery").orElseThrow().getId());
        assertEquals(legacyLessons, lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(
                courseRepository.findBySlug("sql-mastery").orElseThrow()).size());

        long courseCount = courseRepository.count();
        long lessonCount = lessonRepository.count();
        long projectCount = projectRepository.count();
        seeder.run();

        assertEquals(courseCount, courseRepository.count());
        assertEquals(lessonCount, lessonRepository.count());
        assertEquals(projectCount, projectRepository.count());
        assertEquals(legacyId, courseRepository.findBySlug("sql-mastery").orElseThrow().getId());

        String body = mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode list = objectMapper.readTree(body);
        for (String slug : IMPORTED_SLUGS) {
            int matches = 0;
            for (JsonNode item : list) {
                if (slug.equals(item.get("slug").asText())) matches++;
            }
            assertEquals(1, matches, "duplicate or missing course: " + slug);
        }
        JsonNode legacy = null;
        for (JsonNode item : list) {
            if ("sql-mastery".equals(item.get("slug").asText())) legacy = item;
        }
        assertTrue(legacy != null, "existing legacy course must remain listed");
    }
}
