package com.srhcodeverse.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.CourseModule;
import com.srhcodeverse.backend.entity.CourseProblem;
import com.srhcodeverse.backend.entity.CourseProject;
import com.srhcodeverse.backend.entity.CourseResource;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
import com.srhcodeverse.backend.repository.CourseModuleRepository;
import com.srhcodeverse.backend.repository.CourseProblemRepository;
import com.srhcodeverse.backend.repository.CourseProjectRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.repository.CourseResourceRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Targeted, idempotent startup sync for the two testing courses:
 * {@code manual-testing-with-ai} and {@code selenium-automation-testing}.
 *
 * <p>Unlike {@code CourseContentSeeder} and {@code CourseContentSyncRunner},
 * this runner only performs two indexed slug lookups on normal startups and
 * never scans or modifies any existing course. If either testing course (or
 * any of its modules, lessons, problems, projects, or resources) is missing,
 * it safely inserts only the missing rows from {@code content/courses.json}.
 */
@Component
@ConditionalOnProperty(
        name = "codeverse.content.sync-testing-courses",
        havingValue = "true",
        matchIfMissing = true
)
public class CourseTestingCatalogSyncRunner implements ApplicationRunner {

    static final Set<String> TARGET_SLUGS = Set.of(
            "manual-testing-with-ai",
            "selenium-automation-testing"
    );

    private static final int EXPECTED_MODULE_COUNT = 7;

    private final CourseRepository courseRepository;
    private final CourseModuleRepository moduleRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseProblemRepository problemRepository;
    private final CourseProjectRepository projectRepository;
    private final CourseResourceRepository resourceRepository;
    private final ObjectMapper objectMapper;

    public CourseTestingCatalogSyncRunner(
            CourseRepository courseRepository,
            CourseModuleRepository moduleRepository,
            CourseLessonRepository lessonRepository,
            CourseProblemRepository problemRepository,
            CourseProjectRepository projectRepository,
            CourseResourceRepository resourceRepository,
            ObjectMapper objectMapper) {
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.lessonRepository = lessonRepository;
        this.problemRepository = problemRepository;
        this.projectRepository = projectRepository;
        this.resourceRepository = resourceRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        syncMissingTestingCourses();
    }

    /**
     * Inserts missing testing courses and missing child records without
     * overwriting existing courses or trainer-authored edits.
     *
     * @return number of target courses that received new records
     */
    @Transactional
    public int syncMissingTestingCourses() {
        List<String> needingSync = new ArrayList<>();
        for (String slug : TARGET_SLUGS) {
            if (needsSync(slug)) {
                needingSync.add(slug);
            }
        }
        if (needingSync.isEmpty()) {
            return 0;
        }

        int synced = 0;
        try (InputStream in = new ClassPathResource("content/courses.json").getInputStream()) {
            JsonNode root = objectMapper.readTree(in);
            for (JsonNode node : root) {
                String slug = text(node, "slug");
                if (!needingSync.contains(slug)) {
                    continue;
                }
                if (syncCourseNode(node, slug)) {
                    synced++;
                }
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to sync testing courses from content/courses.json", ex);
        }

        if (synced > 0) {
            System.out.println("KodingTree: synced " + synced + " testing course(s): " + needingSync);
        }
        return synced;
    }

    private boolean needsSync(String slug) {
        Course existing = courseRepository.findBySlug(slug).orElse(null);
        if (existing == null) {
            return true;
        }
        if (moduleRepository.countByCourse(existing) < EXPECTED_MODULE_COUNT) {
            return true;
        }
        if (lessonRepository.countByCourse(existing) == 0) {
            return true;
        }
        if (problemRepository.findByCourseOrderByIdAsc(existing).isEmpty()) {
            return true;
        }
        if (projectRepository.findByCourseOrderByIdAsc(existing).isEmpty()) {
            return true;
        }
        return resourceRepository.findByCourseOrderByIdAsc(existing).isEmpty();
    }

    private boolean syncCourseNode(JsonNode n, String slug) {
        boolean changed = false;

        Course course = courseRepository.findBySlug(slug).orElse(null);
        if (course == null) {
            course = courseRepository.save(Course.builder()
                    .slug(slug)
                    .title(text(n, "title"))
                    .shortDescription(text(n, "shortDescription"))
                    .detailedDescription(text(n, "detailedDescription"))
                    .category(text(n, "category"))
                    .difficulty(text(n, "difficulty"))
                    .level(text(n, "level"))
                    .thumbnail(text(n, "thumbnail"))
                    .instructor("Koding Tree")
                    .estimatedDurationMinutes(n.path("estimatedDurationMinutes").asInt())
                    .lessonCount(n.path("lessonCount").asInt())
                    .problemCount(n.path("problemCount").asInt())
                    .learningObjectives(joinArray(n.path("learningObjectives")))
                    .prerequisites(joinArray(n.path("prerequisites")))
                    .skillsGained(joinArray(n.path("skillsGained")))
                    .courseType("FREE")
                    .price(BigDecimal.ZERO)
                    .currency("INR")
                    .published(Boolean.TRUE)
                    .enrollmentEnabled(Boolean.TRUE)
                    .archived(Boolean.FALSE)
                    .build());
            changed = true;
        }

        // Ensure CourseModule rows exist so Trainer Curriculum Builder works identically.
        Map<Integer, CourseModule> modulesByOrder = new HashMap<>();
        for (CourseModule mod : moduleRepository.findByCourseOrderByModuleOrderAsc(course)) {
            if (mod.getModuleOrder() != null) {
                modulesByOrder.put(mod.getModuleOrder(), mod);
            }
        }
        JsonNode modulesNode = n.path("modules");
        if (modulesNode.isArray()) {
            for (int i = 0; i < modulesNode.size(); i++) {
                int order = i + 1;
                if (!modulesByOrder.containsKey(order)) {
                    String modTitle = modulesNode.get(i).asText();
                    CourseModule created = moduleRepository.save(CourseModule.builder()
                            .course(course)
                            .title(modTitle)
                            .description(modTitle)
                            .moduleOrder(order)
                            .build());
                    modulesByOrder.put(order, created);
                    changed = true;
                }
            }
        }

        // Insert missing lessons and link unlinked lessons to their CourseModule.
        Map<String, CourseLesson> existingLessons = new HashMap<>();
        for (CourseLesson l : lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course)) {
            existingLessons.put(lessonKey(l.getModuleOrder(), l.getLessonOrder()), l);
            if (l.getModule() == null) {
                CourseModule mod = modulesByOrder.get(l.getModuleOrder());
                if (mod != null) {
                    l.setModule(mod);
                    lessonRepository.save(l);
                    changed = true;
                }
            }
        }
        for (JsonNode l : n.path("lessons")) {
            int moduleOrder = l.path("moduleOrder").asInt();
            int lessonOrder = l.path("lessonOrder").asInt();
            String key = lessonKey(moduleOrder, lessonOrder);
            if (existingLessons.containsKey(key)) {
                continue;
            }
            CourseModule mod = modulesByOrder.get(moduleOrder);
            CourseLesson saved = lessonRepository.save(CourseLesson.builder()
                    .course(course)
                    .module(mod)
                    .moduleName(text(l, "moduleName"))
                    .moduleOrder(moduleOrder)
                    .lessonOrder(lessonOrder)
                    .title(text(l, "title"))
                    .description(text(l, "description"))
                    .lessonContent(optionalText(l, "lessonContent"))
                    .videoUrl(optionalText(l, "videoUrl"))
                    .codeExample(optionalText(l, "codeExample"))
                    .exercise(optionalText(l, "exercise"))
                    .quiz(optionalText(l, "quiz"))
                    .learningObjectives(optionalText(l, "learningObjectives"))
                    .commonMistakes(optionalText(l, "commonMistakes"))
                    .expectedOutput(optionalText(l, "expectedOutput"))
                    .resources(optionalText(l, "resources"))
                    .estimatedMinutes(l.path("estimatedMinutes").asInt())
                    .build());
            existingLessons.put(key, saved);
            changed = true;
        }

        // Insert missing practice problems.
        Map<String, CourseProblem> existingProblems = new HashMap<>();
        for (CourseProblem p : problemRepository.findByCourseOrderByIdAsc(course)) {
            existingProblems.put(norm(p.getTitle()), p);
        }
        for (JsonNode p : n.path("problems")) {
            String key = norm(text(p, "title"));
            if (existingProblems.containsKey(key)) {
                continue;
            }
            CourseProblem saved = problemRepository.save(CourseProblem.builder()
                    .course(course)
                    .title(text(p, "title"))
                    .statement(text(p, "statement"))
                    .description(text(p, "description"))
                    .difficulty(text(p, "difficulty"))
                    .topic(text(p, "topic"))
                    .tags(text(p, "tags"))
                    .expectedInput(text(p, "expectedInput"))
                    .expectedOutput(text(p, "expectedOutput"))
                    .exampleInput(text(p, "exampleInput"))
                    .exampleOutput(text(p, "exampleOutput"))
                    .explanation(text(p, "explanation"))
                    .constraintsText(text(p, "constraints"))
                    .starterCode(text(p, "starterCode"))
                    .solution(text(p, "solution"))
                    .xp(p.path("xp").asInt())
                    .estimatedTimeMinutes(p.path("estimatedTimeMinutes").asInt())
                    .build());
            existingProblems.put(key, saved);
            changed = true;
        }

        // Insert missing projects.
        Map<String, CourseProject> existingProjects = new HashMap<>();
        for (CourseProject p : projectRepository.findByCourseOrderByIdAsc(course)) {
            existingProjects.put(norm(p.getTitle()), p);
        }
        for (JsonNode p : n.path("projects")) {
            String key = norm(text(p, "title"));
            if (existingProjects.containsKey(key)) {
                continue;
            }
            CourseProject saved = projectRepository.save(CourseProject.builder()
                    .course(course)
                    .title(text(p, "title"))
                    .description(text(p, "description"))
                    .requirements(text(p, "requirements"))
                    .technologies(text(p, "technologies"))
                    .features(text(p, "features"))
                    .difficulty(text(p, "difficulty"))
                    .outcome(text(p, "outcome"))
                    .build());
            existingProjects.put(key, saved);
            changed = true;
        }

        // Insert missing resources.
        Map<String, CourseResource> existingResources = new HashMap<>();
        for (CourseResource r : resourceRepository.findByCourseOrderByIdAsc(course)) {
            existingResources.put(norm(r.getTitle()), r);
        }
        for (JsonNode r : n.path("resources")) {
            String key = norm(text(r, "title"));
            if (existingResources.containsKey(key)) {
                continue;
            }
            CourseResource saved = resourceRepository.save(CourseResource.builder()
                    .course(course)
                    .title(text(r, "title"))
                    .provider(text(r, "provider"))
                    .url(text(r, "url"))
                    .type(text(r, "type"))
                    .free(r.path("free").asBoolean())
                    .description(text(r, "description"))
                    .build());
            existingResources.put(key, saved);
            changed = true;
        }

        return changed;
    }

    private String text(JsonNode node, String field) {
        return node.path(field).asText("");
    }

    private String optionalText(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? null : text;
    }

    private String joinArray(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node != null && node.isArray()) {
            node.forEach(v -> values.add(v.asText()));
        }
        return String.join("\n", values);
    }

    private String lessonKey(Integer moduleOrder, Integer lessonOrder) {
        return (moduleOrder == null ? 0 : moduleOrder) + ":" + (lessonOrder == null ? 0 : lessonOrder);
    }

    private String norm(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
