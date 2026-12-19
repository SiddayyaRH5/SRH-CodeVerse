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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:kodingtreecourses;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=kodingtree-test-secret-key",
        "spring.security.oauth2.client.registration.google.client-id=test",
        "spring.security.oauth2.client.registration.google.client-secret=test",
        "spring.security.oauth2.client.registration.github.client-id=test",
        "spring.security.oauth2.client.registration.github.client-secret=test",
        "codeverse.content.seed-on-startup=true"
})
class KodingTreeCoursesIntegrationTest {

    private static final Map<String, String> IMPORTED = Map.of(
            "java-full-stack-development-with-gen-ai", "Java Full Stack Development with Gen AI",
            "python-full-stack-development-with-gen-ai", "Python Full Stack Development with Gen AI",
            "manual-testing-with-ai", "Manual Testing with AI",
            "selenium-automation-testing", "Selenium Automation Testing",
            "playwright-with-ai", "Playwright with AI",
            "advanced-selenium-rest-assured-with-devops-tools",
            "Advanced selenium/Rest assured with devops tools");

    private static final List<String> ORIGINAL_CATALOG = List.of(
            "java-programming", "python-programming", "javascript", "html-css", "react-js",
            "sql-mysql", "spring-boot", "data-structures-algorithms", "git-github",
            "full-stack-web-development");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseLessonRepository lessonRepository;
    @Autowired private CourseProjectRepository projectRepository;
    @Autowired private KodingTreeCourseSeeder seeder;

    @Test
    void importedCoursesAreSeededOnceAndKeepExistingCoursesIntact() throws Exception {
        Long existingId = courseRepository.findBySlug("java-programming").orElseThrow().getId();

        for (Map.Entry<String, String> entry : IMPORTED.entrySet()) {
            Course course = courseRepository.findBySlug(entry.getKey()).orElseThrow();
            assertEquals(entry.getValue(), course.getTitle());
            assertEquals("FREE", course.getCourseType());
            assertTrue(course.getLessonCount() > 0);
            assertFalse(lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course).isEmpty());
        }
        for (String slug : ORIGINAL_CATALOG) {
            assertTrue(courseRepository.findBySlug(slug).isPresent(), slug);
        }
        assertEquals(existingId, courseRepository.findBySlug("java-programming").orElseThrow().getId());

        long courseCount = courseRepository.count();
        long lessonCount = lessonRepository.count();
        long projectCount = projectRepository.count();
        seeder.run();

        assertEquals(courseCount, courseRepository.count());
        assertEquals(lessonCount, lessonRepository.count());
        assertEquals(projectCount, projectRepository.count());
        assertEquals(existingId, courseRepository.findBySlug("java-programming").orElseThrow().getId());

        String body = mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode list = objectMapper.readTree(body);
        for (String slug : IMPORTED.keySet()) {
            int matches = 0;
            for (JsonNode item : list) {
                if (slug.equals(item.get("slug").asText())) matches++;
            }
            assertEquals(1, matches, "duplicate or missing course: " + slug);
        }
    }

    @Test
    void importedCourseDetailUsesExistingSchemaAndInternalCurriculum() throws Exception {
        String body = mockMvc.perform(get("/api/courses/java-full-stack-development-with-gen-ai"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode detail = objectMapper.readTree(body);
        assertEquals("Java Full Stack Development with Gen AI", detail.get("title").asText());
        assertTrue(detail.get("lessons").size() > 0);
        assertNotNull(detail.get("skillsGained"));
        assertTrue(detail.get("skillsGained").size() > 0);
        assertFalse(body.toLowerCase().contains("kodingtree.com"));

        String pythonDetail = mockMvc.perform(get("/api/courses/python-full-stack-development-with-gen-ai"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode python = objectMapper.readTree(pythonDetail);
        assertEquals(4, python.get("projects").size());
        assertEquals("Flight Booking API", python.get("projects").get(0).get("title").asText());
        assertFalse(pythonDetail.toLowerCase().contains("kodingtree.com"));
    }
}
