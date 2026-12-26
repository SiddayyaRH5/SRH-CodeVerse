package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.CurriculumLessonRequest;
import com.srhcodeverse.backend.dto.CurriculumModuleRequest;
import com.srhcodeverse.backend.dto.CurriculumReorderRequest;
import com.srhcodeverse.backend.dto.CurriculumResponse;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.CourseModule;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
import com.srhcodeverse.backend.repository.CourseModuleRepository;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.repository.LessonBookmarkRepository;
import com.srhcodeverse.backend.repository.LessonNoteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Trainer curriculum builder.
 *
 * Modules are stored in course_modules (stable ids). CourseLesson.moduleName and
 * moduleOrder remain the student-facing representation and are kept in sync on
 * every write, so existing learning APIs are untouched.
 *
 * Every operation locks the course row and verifies ownership through
 * CourseManagementService (Phase B rules: owner or administrator).
 */
@Service
public class CurriculumService {

    private final CourseManagementService courseManagement;
    private final CourseRepository courseRepository;
    private final CourseModuleRepository moduleRepository;
    private final CourseLessonRepository lessonRepository;
    @Autowired(required = false)
    private CacheInvalidationService cacheInvalidationService;
    private final CourseProgressRepository progressRepository;
    private final LessonBookmarkRepository bookmarkRepository;
    private final LessonNoteRepository noteRepository;
    private final CoursePricing pricing;

    public CurriculumService(CourseManagementService courseManagement, CourseRepository courseRepository,
                             CourseModuleRepository moduleRepository, CourseLessonRepository lessonRepository,
                             CourseProgressRepository progressRepository, LessonBookmarkRepository bookmarkRepository,
                             LessonNoteRepository noteRepository, CoursePricing pricing) {
        this.courseManagement = courseManagement;
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.lessonRepository = lessonRepository;
        this.progressRepository = progressRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.noteRepository = noteRepository;
        this.pricing = pricing;
    }

    // ---------------------------------------------------------------- read

    @Transactional
    public CurriculumResponse getCurriculum(String slug, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        materializeLegacyModules(course);
        return buildCurriculum(course);
    }

    // -------------------------------------------------------------- modules

    @Transactional
    public CurriculumResponse.ModuleView createModule(String slug, CurriculumModuleRequest request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        materializeLegacyModules(course);
        int order = moduleRepository.findByCourseOrderByModuleOrderAsc(course).stream()
                .mapToInt(CourseModule::getModuleOrder).max().orElse(-1) + 1;
        CourseModule module = moduleRepository.save(CourseModule.builder()
                .course(course)
                .title(request.title().trim())
                .description(trimToNull(request.description()))
                .moduleOrder(order)
                .build());
        return moduleView(module);
    }

    @Transactional
    public CurriculumResponse.ModuleView updateModule(String slug, Long moduleId,
                                                      CurriculumModuleRequest request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseModule module = moduleOf(course, moduleId);
        module.setTitle(request.title().trim());
        module.setDescription(trimToNull(request.description()));
        moduleRepository.save(module);
        syncLessonsWithModule(module);
        return moduleView(module);
    }

    @Transactional
    public void deleteModule(String slug, Long moduleId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseModule module = moduleOf(course, moduleId);
        long lessonCount = lessonRepository.countByModule(module);
        if (lessonCount > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This module contains " + lessonCount + " lesson(s). Move or delete its lessons first.");
        }
        moduleRepository.delete(module);
        moduleRepository.flush();
        normalizeModuleOrders(course);
    }

    // -------------------------------------------------------------- lessons

    @Transactional
    public CurriculumResponse.LessonView createLesson(String slug, CurriculumLessonRequest request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        materializeLegacyModules(course);
        CourseModule module = moduleOf(course, request.moduleId());
        VideoUrlValidator.ValidatedVideo validatedVideo = VideoUrlValidator.validateVideoUrl(request.videoUrl());
        CourseLesson lesson = CourseLesson.builder()
                .course(course)
                .module(module)
                .moduleName(module.getTitle())
                .moduleOrder(module.getModuleOrder())
                .lessonOrder(nextLessonOrder(module))
                .title(request.title().trim())
                .description(request.description().trim())
                .lessonContent(trimToNull(request.lessonContent()))
                .videoUrl(validatedVideo.url())
                .videoProvider(validatedVideo.provider())
                .codeExample(trimToNull(request.codeExample()))
                .exercise(trimToNull(request.exercise()))
                .quiz(trimToNull(request.quiz()))
                .learningObjectives(trimToNull(request.learningObjectives()))
                .commonMistakes(trimToNull(request.commonMistakes()))
                .expectedOutput(trimToNull(request.expectedOutput()))
                .resources(trimToNull(request.resources()))
                .estimatedMinutes(request.estimatedMinutes())
                .build();
        lessonRepository.save(lesson);
        refreshLessonCount(course);
        return lessonView(lesson);
    }

    @Transactional
    public CurriculumResponse.LessonView updateLesson(String slug, Long lessonId,
                                                      CurriculumLessonRequest request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseLesson lesson = lessonRepository.findByIdAndCourse(lessonId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found in this course"));
        CourseModule target = moduleOf(course, request.moduleId());

        CourseModule previous = lesson.getModule();
        if (previous == null || !Objects.equals(previous.getId(), target.getId())) {
            int nextOrder = nextLessonOrder(target);
            lesson.setModule(target);
            lesson.setModuleName(target.getTitle());
            lesson.setModuleOrder(target.getModuleOrder());
            lesson.setLessonOrder(nextOrder);
            if (previous != null) {
                normalizeLessonOrders(previous);
            }
        }

        VideoUrlValidator.ValidatedVideo validatedVideo = VideoUrlValidator.validateVideoUrl(request.videoUrl());
        lesson.setTitle(request.title().trim());
        lesson.setDescription(request.description().trim());
        lesson.setLessonContent(trimToNull(request.lessonContent()));
        lesson.setVideoUrl(validatedVideo.url());
        lesson.setVideoProvider(validatedVideo.provider());
        lesson.setCodeExample(trimToNull(request.codeExample()));
        lesson.setExercise(trimToNull(request.exercise()));
        lesson.setQuiz(trimToNull(request.quiz()));
        lesson.setLearningObjectives(trimToNull(request.learningObjectives()));
        lesson.setCommonMistakes(trimToNull(request.commonMistakes()));
        lesson.setExpectedOutput(trimToNull(request.expectedOutput()));
        lesson.setResources(trimToNull(request.resources()));
        lesson.setEstimatedMinutes(request.estimatedMinutes());
        lessonRepository.save(lesson);
        return lessonView(lesson);
    }

    @Transactional
    public CurriculumResponse.LessonView updateLessonVideo(String slug, Long lessonId,
                                                           String videoUrl, String thumbnailUrl,
                                                           Integer durationSeconds, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseLesson lesson = lessonRepository.findByIdAndCourse(lessonId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found in this course"));
        VideoUrlValidator.ValidatedVideo validated = VideoUrlValidator.validateVideoUrl(videoUrl);
        String safeThumb = VideoUrlValidator.validateOptionalHttpUrl(thumbnailUrl, "Video thumbnail URL");
        if (durationSeconds != null && durationSeconds < 0) {
            throw new IllegalArgumentException("Video duration must not be negative");
        }
        lesson.setVideoUrl(validated.url());
        lesson.setVideoProvider(validated.provider());
        lesson.setVideoThumbnailUrl(safeThumb);
        lesson.setVideoDurationSeconds(durationSeconds);
        lessonRepository.save(lesson);
        return lessonView(lesson);
    }

    @Transactional
    public void deleteLesson(String slug, Long lessonId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseLesson lesson = lessonRepository.findByIdAndCourse(lessonId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found in this course"));

        String references = learningReferences(lesson);
        if (!references.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This lesson cannot be deleted because it has " + references
                            + ". Existing learning history must be preserved; archive the course or keep the lesson instead.");
        }

        CourseModule module = lesson.getModule();
        lessonRepository.delete(lesson);
        lessonRepository.flush();
        normalizeLessonOrders(module);
        refreshLessonCount(course);
    }

    // ------------------------------------------------------------- reorder

    @Transactional
    public CurriculumResponse reorder(String slug, CurriculumReorderRequest request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        materializeLegacyModules(course);

        List<CourseModule> modules = moduleRepository.findByCourseOrderByModuleOrderAsc(course);
        List<CourseLesson> lessons = lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course);

        Map<Long, CourseModule> moduleById = modules.stream()
                .collect(Collectors.toMap(CourseModule::getId, module -> module));
        Map<Long, CourseLesson> lessonById = lessons.stream()
                .collect(Collectors.toMap(CourseLesson::getId, lesson -> lesson));

        List<Long> moduleIds = request.moduleIds();
        if (new HashSet<>(moduleIds).size() != moduleIds.size()) {
            throw new IllegalArgumentException("Duplicate module ids are not allowed");
        }
        if (!new HashSet<>(moduleIds).equals(moduleById.keySet())) {
            throw new IllegalArgumentException("moduleIds must contain every module of this course exactly once");
        }

        Map<Long, List<Long>> lessonsByModule = new LinkedHashMap<>();
        if (request.lessons() != null) {
            for (CurriculumReorderRequest.ModuleLessons entry : request.lessons()) {
                if (!moduleById.containsKey(entry.moduleId())) {
                    throw new IllegalArgumentException("Module " + entry.moduleId() + " does not belong to this course");
                }
                List<Long> ids = entry.lessonIds() == null ? List.of() : entry.lessonIds();
                if (lessonsByModule.put(entry.moduleId(), ids) != null) {
                    throw new IllegalArgumentException("Each module may appear only once in lessons");
                }
            }
        }
        if (lessonsByModule.size() != moduleById.size()) {
            throw new IllegalArgumentException("lessons must list every module (use an empty list for empty modules)");
        }

        List<Long> flatLessonIds = lessonsByModule.values().stream().flatMap(List::stream).toList();
        if (new HashSet<>(flatLessonIds).size() != flatLessonIds.size()) {
            throw new IllegalArgumentException("Duplicate lesson ids are not allowed");
        }
        if (!new HashSet<>(flatLessonIds).equals(lessonById.keySet())) {
            throw new IllegalArgumentException("lessons must contain every lesson of this course exactly once");
        }

        // Two-pass module ordering avoids unique-constraint conflicts during swaps.
        for (int index = 0; index < moduleIds.size(); index++) {
            moduleById.get(moduleIds.get(index)).setModuleOrder(-(index + 1));
        }
        moduleRepository.flush();
        for (int index = 0; index < moduleIds.size(); index++) {
            moduleById.get(moduleIds.get(index)).setModuleOrder(index);
        }
        moduleRepository.flush();

        for (Map.Entry<Long, List<Long>> entry : lessonsByModule.entrySet()) {
            CourseModule module = moduleById.get(entry.getKey());
            List<Long> ids = entry.getValue();
            for (int index = 0; index < ids.size(); index++) {
                CourseLesson lesson = lessonById.get(ids.get(index));
                lesson.setModule(module);
                lesson.setModuleName(module.getTitle());
                lesson.setModuleOrder(module.getModuleOrder());
                lesson.setLessonOrder(index);
            }
        }
        lessonRepository.flush();
        return buildCurriculum(course);
    }

    // ------------------------------------------------------------- helpers

    private CourseModule moduleOf(Course course, Long moduleId) {
        if (moduleId == null) {
            throw new IllegalArgumentException("Module is required");
        }
        return moduleRepository.findByIdAndCourse(moduleId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Module not found in this course"));
    }

    private int nextLessonOrder(CourseModule module) {
        return lessonRepository.findByModuleOrderByLessonOrderAsc(module).stream()
                .mapToInt(CourseLesson::getLessonOrder).max().orElse(-1) + 1;
    }

    private void syncLessonsWithModule(CourseModule module) {
        for (CourseLesson lesson : lessonRepository.findByModuleOrderByLessonOrderAsc(module)) {
            lesson.setModuleName(module.getTitle());
            lesson.setModuleOrder(module.getModuleOrder());
        }
    }

    private void normalizeModuleOrders(Course course) {
        List<CourseModule> modules = moduleRepository.findByCourseOrderByModuleOrderAsc(course);
        for (int index = 0; index < modules.size(); index++) {
            modules.get(index).setModuleOrder(-(index + 1));
        }
        moduleRepository.flush();
        for (int index = 0; index < modules.size(); index++) {
            modules.get(index).setModuleOrder(index);
        }
        moduleRepository.flush();
        modules.forEach(this::syncLessonsWithModule);
    }

    private void normalizeLessonOrders(CourseModule module) {
        if (module == null) {
            return;
        }
        List<CourseLesson> lessons = lessonRepository.findByModuleOrderByLessonOrderAsc(module);
        for (int index = 0; index < lessons.size(); index++) {
            lessons.get(index).setLessonOrder(index);
        }
        lessonRepository.flush();
    }

    /**
     * Materializes modules for lessons created before the module table existed.
     * Relative order is preserved; student-facing module names are unchanged.
     */
    private void materializeLegacyModules(Course course) {
        List<CourseModule> modules = new ArrayList<>(moduleRepository.findByCourseOrderByModuleOrderAsc(course));
        Set<Integer> usedOrders = modules.stream().map(CourseModule::getModuleOrder).collect(Collectors.toSet());
        int nextOrder = modules.stream().mapToInt(CourseModule::getModuleOrder).max().orElse(-1) + 1;

        for (CourseLesson lesson : lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course)) {
            if (lesson.getModule() != null) {
                continue;
            }
            String name = lesson.getModuleName() == null || lesson.getModuleName().isBlank()
                    ? "Module " + (lesson.getModuleOrder() == null ? 1 : lesson.getModuleOrder() + 1)
                    : lesson.getModuleName();
            CourseModule module = modules.stream()
                    .filter(candidate -> candidate.getTitle().equals(name))
                    .findFirst().orElse(null);
            if (module == null) {
                int desired = lesson.getModuleOrder() == null ? nextOrder : lesson.getModuleOrder();
                int order = usedOrders.contains(desired) ? nextOrder : desired;
                nextOrder = Math.max(nextOrder, order) + 1;
                usedOrders.add(order);
                module = moduleRepository.save(CourseModule.builder()
                        .course(course).title(name).moduleOrder(order).build());
                modules.add(module);
            }
            lesson.setModule(module);
            lesson.setModuleName(module.getTitle());
            lesson.setModuleOrder(module.getModuleOrder());
        }
        lessonRepository.flush();
    }

    private void refreshLessonCount(Course course) {
        course.setLessonCount((int) lessonRepository.countByCourse(course));
        courseRepository.save(course);
        if (cacheInvalidationService != null) {
            cacheInvalidationService.invalidateCourse(course.getSlug());
        }
    }

    /** Non-empty when student learning records reference this lesson. */
    private String learningReferences(CourseLesson lesson) {
        List<String> references = new ArrayList<>();
        boolean progress = progressRepository.findByCourse(lesson.getCourse()).stream()
                .anyMatch(record -> referencesLesson(record, lesson.getId()));
        if (progress) {
            references.add("student progress records");
        }
        if (bookmarkRepository.countByLesson(lesson) > 0) {
            references.add("student bookmarks");
        }
        if (noteRepository.countByLesson(lesson) > 0) {
            references.add("student notes");
        }
        return String.join(", ", references);
    }

    private boolean referencesLesson(CourseProgress record, Long lessonId) {
        if (Objects.equals(record.getCurrentLessonId(), lessonId)) {
            return true;
        }
        String completed = record.getCompletedLessonIds();
        if (completed == null || completed.isBlank()) {
            return false;
        }
        return Arrays.stream(completed.split(","))
                .map(String::trim)
                .anyMatch(value -> value.equals(String.valueOf(lessonId)));
    }

    private CurriculumResponse buildCurriculum(Course course) {
        List<CurriculumResponse.ModuleView> modules = moduleRepository
                .findByCourseOrderByModuleOrderAsc(course).stream()
                .map(this::moduleView)
                .toList();
        return new CurriculumResponse(course.getSlug(), course.getTitle(), courseStatus(course),
                (int) lessonRepository.countByCourse(course), modules);
    }

    private CurriculumResponse.ModuleView moduleView(CourseModule module) {
        List<CurriculumResponse.LessonView> lessons = lessonRepository
                .findByModuleOrderByLessonOrderAsc(module).stream()
                .map(this::lessonView)
                .toList();
        return new CurriculumResponse.ModuleView(module.getId(), module.getTitle(), module.getDescription(),
                module.getModuleOrder(), lessons.size(), lessons);
    }

    private CurriculumResponse.LessonView lessonView(CourseLesson lesson) {
        return new CurriculumResponse.LessonView(lesson.getId(),
                lesson.getModule() == null ? null : lesson.getModule().getId(),
                lesson.getTitle(), lesson.getDescription(), lessonType(lesson), lesson.getLessonOrder(),
                lesson.getEstimatedMinutes(), lesson.getVideoUrl(), lesson.getLessonContent(),
                lesson.getCodeExample(), lesson.getExercise(), lesson.getQuiz(), lesson.getLearningObjectives(),
                lesson.getCommonMistakes(), lesson.getExpectedOutput(), lesson.getResources());
    }

    /** Derived from the existing content fields; no new stored lesson type is invented. */
    private String lessonType(CourseLesson lesson) {
        if (lesson.getVideoUrl() != null && !lesson.getVideoUrl().isBlank()) {
            return "VIDEO";
        }
        if (notBlank(lesson.getCodeExample()) || notBlank(lesson.getExercise())) {
            return "CODING";
        }
        return "TEXT";
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String courseStatus(Course course) {
        if (Boolean.TRUE.equals(course.getArchived())) {
            return "ARCHIVED";
        }
        return pricing.published(course) ? "PUBLISHED" : "DRAFT";
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
