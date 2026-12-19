package com.srhcodeverse.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.CourseProject;
import com.srhcodeverse.backend.entity.CourseResource;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
import com.srhcodeverse.backend.repository.CourseProjectRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.repository.CourseResourceRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Idempotently ensures the six Koding Tree training programs imported into the
 * shared course catalog exist in the database. They use the same Course rows,
 * lessons, projects and API as every other CodeVerse course; no parallel course
 * model or client-side catalog is involved.
 *
 * Existing rows are never overwritten or re-created, so course IDs, progress,
 * enrollments and unrelated data are preserved. Courses are matched by their
 * unique slug and content is only filled in when a course has no content yet.
 */
@Component
public class KodingTreeCourseSeeder implements CommandLineRunner {

    public static final List<String> IMPORTED_SLUGS = List.of(
            "java-full-stack-development-with-gen-ai",
            "python-full-stack-development-with-gen-ai",
            "manual-testing-with-ai",
            "selenium-automation-testing",
            "playwright-with-ai",
            "advanced-selenium-rest-assured-with-devops-tools"
    );

    private static final Set<String> IMPORTED_SLUG_SET = new LinkedHashSet<>(IMPORTED_SLUGS);

    private final CourseRepository courseRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseProjectRepository projectRepository;
    private final CourseResourceRepository resourceRepository;
    private final ObjectMapper objectMapper;

    public KodingTreeCourseSeeder(CourseRepository courseRepository,
            CourseLessonRepository lessonRepository,
            CourseProjectRepository projectRepository,
            CourseResourceRepository resourceRepository,
            ObjectMapper objectMapper) {
        this.courseRepository = courseRepository;
        this.lessonRepository = lessonRepository;
        this.projectRepository = projectRepository;
        this.resourceRepository = resourceRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(String... args) {
        int created = 0;
        try (InputStream in = new ClassPathResource("content/courses.json").getInputStream()) {
            JsonNode root = objectMapper.readTree(in);
            for (JsonNode n : root) {
                String slug = n.path("slug").asText();
                if (!IMPORTED_SLUG_SET.contains(slug)) continue;

                Course course = courseRepository.findBySlug(slug).orElse(null);
                if (course == null) {
                    course = courseRepository.save(Course.builder()
                            .slug(slug)
                            .title(n.path("title").asText())
                            .shortDescription(n.path("shortDescription").asText())
                            .detailedDescription(n.path("detailedDescription").asText())
                            .category(n.path("category").asText())
                            .difficulty(n.path("difficulty").asText())
                            .level(n.path("level").asText())
                            .thumbnail(n.path("thumbnail").asText())
                            .estimatedDurationMinutes(n.path("estimatedDurationMinutes").asInt())
                            .lessonCount(n.path("lessonCount").asInt())
                            .problemCount(n.path("problemCount").asInt())
                            .learningObjectives(joinArray(n.path("learningObjectives")))
                            .prerequisites(joinArray(n.path("prerequisites")))
                            .skillsGained(joinArray(n.path("skillsGained")))
                            .courseType("FREE")
                            .price(BigDecimal.ZERO)
                            .currency("INR")
                            .published(true)
                            .enrollmentEnabled(true)
                            .archived(false)
                            .build());
                    created++;
                }

                if (lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course).isEmpty()) {
                    for (JsonNode l : n.path("lessons")) {
                        lessonRepository.save(CourseLesson.builder()
                                .course(course)
                                .moduleName(l.path("moduleName").asText())
                                .moduleOrder(l.path("moduleOrder").asInt())
                                .lessonOrder(l.path("lessonOrder").asInt())
                                .title(l.path("title").asText())
                                .description(l.path("description").asText())
                                .lessonContent(textOrNull(l, "lessonContent"))
                                .codeExample(textOrNull(l, "codeExample"))
                                .expectedOutput(textOrNull(l, "expectedOutput"))
                                .exercise(textOrNull(l, "exercise"))
                                .learningObjectives(textOrNull(l, "learningObjectives"))
                                .commonMistakes(textOrNull(l, "commonMistakes"))
                                .resources(textOrNull(l, "resources"))
                                .quiz(textOrNull(l, "quiz"))
                                .estimatedMinutes(l.path("estimatedMinutes").asInt(20))
                                .build());
                    }
                }

                if (projectRepository.findByCourseOrderByIdAsc(course).isEmpty()) {
                    for (JsonNode p : n.path("projects")) {
                        projectRepository.save(CourseProject.builder()
                                .course(course)
                                .title(p.path("title").asText())
                                .description(p.path("description").asText())
                                .requirements(p.path("requirements").asText())
                                .technologies(p.path("technologies").asText())
                                .features(p.path("features").asText())
                                .difficulty(p.path("difficulty").asText())
                                .outcome(p.path("outcome").asText())
                                .build());
                    }
                }

                if (resourceRepository.findByCourseOrderByIdAsc(course).isEmpty()) {
                    for (JsonNode r : n.path("resources")) {
                        resourceRepository.save(CourseResource.builder()
                                .course(course)
                                .title(r.path("title").asText())
                                .provider(r.path("provider").asText())
                                .url(r.path("url").asText())
                                .type(r.path("type").asText())
                                .free(r.path("free").asBoolean())
                                .description(r.path("description").asText())
                                .build());
                    }
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Unable to seed imported Koding Tree courses", e);
        }
        if (created > 0) {
            System.out.println("SRH CodeVerse: seeded " + created + " imported Koding Tree courses.");
        }
    }

    private String textOrNull(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    private String joinArray(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node != null && node.isArray()) {
            node.forEach(value -> values.add(value.asText()));
        }
        return String.join("\n", values);
    }
}
