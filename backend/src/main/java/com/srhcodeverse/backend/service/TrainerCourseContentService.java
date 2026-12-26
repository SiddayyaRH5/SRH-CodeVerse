package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.entity.*;
import com.srhcodeverse.backend.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

/**
 * Full CRUD for course-scoped Problems, Projects, Resources, Course Announcements,
 * Cohorts, and Course Preview. Every mutation enforces ownership/assignment and
 * records an audit event.
 */
@Service
public class TrainerCourseContentService {

    private final CourseManagementService courseManagement;
    private final CourseRepository courseRepository;
    private final CourseModuleRepository moduleRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseProblemRepository problemRepository;
    private final CourseProjectRepository projectRepository;
    private final CourseResourceRepository resourceRepository;
    private final AnnouncementRepository announcementRepository;
    private final CohortRepository cohortRepository;
    private final CohortEnrollmentRepository cohortEnrollmentRepository;
    private final CourseProgressRepository progressRepository;
    private final UserRepository userRepository;
    private final TrainerPermissionService permissionService;
    private final AuditLogService auditLogService;
    @Autowired(required = false)
    private CacheInvalidationService cacheInvalidationService;

    public TrainerCourseContentService(
            CourseManagementService courseManagement,
            CourseRepository courseRepository,
            CourseModuleRepository moduleRepository,
            CourseLessonRepository lessonRepository,
            CourseProblemRepository problemRepository,
            CourseProjectRepository projectRepository,
            CourseResourceRepository resourceRepository,
            AnnouncementRepository announcementRepository,
            CohortRepository cohortRepository,
            CohortEnrollmentRepository cohortEnrollmentRepository,
            CourseProgressRepository progressRepository,
            UserRepository userRepository,
            TrainerPermissionService permissionService,
            AuditLogService auditLogService) {
        this.courseManagement = courseManagement;
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.lessonRepository = lessonRepository;
        this.problemRepository = problemRepository;
        this.projectRepository = projectRepository;
        this.resourceRepository = resourceRepository;
        this.announcementRepository = announcementRepository;
        this.cohortRepository = cohortRepository;
        this.cohortEnrollmentRepository = cohortEnrollmentRepository;
        this.progressRepository = progressRepository;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
        this.auditLogService = auditLogService;
    }

    // -------------------------------------------------------------- preview

    @Transactional(readOnly = true)
    public Map<String, Object> preview(String slug, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        List<CourseModule> modules = moduleRepository.findByCourseOrderByModuleOrderAsc(course);
        List<CourseLesson> lessons = lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("course", courseManagement.courseView(course));
        out.put("modules", modules.stream().map(m -> {
            Map<String, Object> mv = new LinkedHashMap<>();
            mv.put("id", m.getId());
            mv.put("title", m.getTitle());
            mv.put("description", m.getDescription());
            mv.put("order", m.getModuleOrder());
            mv.put("lessons", lessons.stream()
                    .filter(l -> (l.getModule() != null && Objects.equals(l.getModule().getId(), m.getId()))
                            || (l.getModule() == null && Objects.equals(l.getModuleOrder(), m.getModuleOrder())))
                    .map(this::lessonPreview)
                    .toList());
            return mv;
        }).toList());
        out.put("lessons", lessons.stream().map(this::lessonPreview).toList());
        out.put("problems", problemRepository.findByCourseOrderByIdAsc(course).stream().map(this::problemMap).toList());
        out.put("projects", projectRepository.findByCourseOrderByIdAsc(course).stream().map(this::projectMap).toList());
        out.put("resources", resourceRepository.findByCourseOrderByIdAsc(course).stream().map(this::resourceMap).toList());
        out.put("announcements", announcementRepository.findByCourseSlugOrderByCreatedAtDesc(slug).stream().map(this::announcementMap).toList());
        return out;
    }

    // ------------------------------------------------------------- problems

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProblems(String slug, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        return problemRepository.findByCourseOrderByIdAsc(course).stream().map(this::problemMap).toList();
    }

    @Transactional
    public Map<String, Object> createProblem(String slug, Map<String, Object> body, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        String title = required(body, "title", "Problem title is required");
        String statement = required(body, "statement", "Problem statement is required");
        String description = str(body, "description", statement);
        CourseProblem saved = problemRepository.save(CourseProblem.builder()
                .course(course)
                .title(title)
                .statement(statement)
                .description(description)
                .difficulty(str(body, "difficulty", "EASY").toUpperCase(Locale.ROOT))
                .topic(str(body, "topic", course.getCategory()))
                .tags(str(body, "tags", null))
                .expectedInput(str(body, "expectedInput", null))
                .expectedOutput(str(body, "expectedOutput", null))
                .exampleInput(str(body, "exampleInput", null))
                .exampleOutput(str(body, "exampleOutput", null))
                .explanation(str(body, "explanation", null))
                .constraintsText(str(body, "constraints", null))
                .starterCode(str(body, "starterCode", null))
                .solution(str(body, "solution", null))
                .xp(intVal(body, "xp", 25))
                .estimatedTimeMinutes(intVal(body, "estimatedTimeMinutes", 15))
                .build());
        course.setProblemCount(problemRepository.findByCourseOrderByIdAsc(course).size());
        courseRepository.save(course);
        invalidateCourseCache(slug);
        auditLogService.record("COURSE_PROBLEM_CREATED", actor, slug, "problemId=" + saved.getId() + ", title=" + title);
        return problemMap(saved);
    }

    @Transactional
    public Map<String, Object> updateProblem(String slug, Long problemId, Map<String, Object> body, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseProblem p = problemRepository.findById(problemId)
                .filter(x -> Objects.equals(x.getCourse().getId(), course.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Problem not found in this course"));
        if (body.containsKey("title")) p.setTitle(required(body, "title", "Problem title is required"));
        if (body.containsKey("statement")) p.setStatement(required(body, "statement", "Problem statement is required"));
        if (body.containsKey("description")) p.setDescription(str(body, "description", p.getStatement()));
        if (body.containsKey("difficulty")) p.setDifficulty(str(body, "difficulty", p.getDifficulty()).toUpperCase(Locale.ROOT));
        if (body.containsKey("topic")) p.setTopic(str(body, "topic", p.getTopic()));
        if (body.containsKey("tags")) p.setTags(str(body, "tags", null));
        if (body.containsKey("expectedInput")) p.setExpectedInput(str(body, "expectedInput", null));
        if (body.containsKey("expectedOutput")) p.setExpectedOutput(str(body, "expectedOutput", null));
        if (body.containsKey("exampleInput")) p.setExampleInput(str(body, "exampleInput", null));
        if (body.containsKey("exampleOutput")) p.setExampleOutput(str(body, "exampleOutput", null));
        if (body.containsKey("explanation")) p.setExplanation(str(body, "explanation", null));
        if (body.containsKey("constraints")) p.setConstraintsText(str(body, "constraints", null));
        if (body.containsKey("starterCode")) p.setStarterCode(str(body, "starterCode", null));
        if (body.containsKey("solution")) p.setSolution(str(body, "solution", null));
        if (body.containsKey("xp")) p.setXp(intVal(body, "xp", p.getXp()));
        if (body.containsKey("estimatedTimeMinutes")) p.setEstimatedTimeMinutes(intVal(body, "estimatedTimeMinutes", p.getEstimatedTimeMinutes()));
        problemRepository.save(p);
        invalidateCourseCache(slug);
        auditLogService.record("COURSE_PROBLEM_UPDATED", actor, slug, "problemId=" + p.getId());
        return problemMap(p);
    }

    @Transactional
    public void deleteProblem(String slug, Long problemId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseProblem p = problemRepository.findById(problemId)
                .filter(x -> Objects.equals(x.getCourse().getId(), course.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Problem not found in this course"));
        problemRepository.delete(p);
        course.setProblemCount(problemRepository.findByCourseOrderByIdAsc(course).size());
        courseRepository.save(course);
        invalidateCourseCache(slug);
        auditLogService.record("COURSE_PROBLEM_DELETED", actor, slug, "problemId=" + problemId);
    }

    private void invalidateCourseCache(String slug) {
        if (cacheInvalidationService != null) {
            cacheInvalidationService.invalidateCourse(slug);
        }
    }

    // ------------------------------------------------------------- projects

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProjects(String slug, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        return projectRepository.findByCourseOrderByIdAsc(course).stream().map(this::projectMap).toList();
    }

    @Transactional
    public Map<String, Object> createProject(String slug, Map<String, Object> body, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseProject saved = projectRepository.save(CourseProject.builder()
                .course(course)
                .title(required(body, "title", "Project title is required"))
                .description(required(body, "description", "Project description is required"))
                .requirements(str(body, "requirements", null))
                .technologies(str(body, "technologies", null))
                .features(str(body, "features", null))
                .difficulty(str(body, "difficulty", "INTERMEDIATE").toUpperCase(Locale.ROOT))
                .outcome(str(body, "outcome", null))
                .build());
        auditLogService.record("COURSE_PROJECT_CREATED", actor, slug, "projectId=" + saved.getId());
        return projectMap(saved);
    }

    @Transactional
    public Map<String, Object> updateProject(String slug, Long projectId, Map<String, Object> body, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseProject p = projectRepository.findById(projectId)
                .filter(x -> Objects.equals(x.getCourse().getId(), course.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found in this course"));
        if (body.containsKey("title")) p.setTitle(required(body, "title", "Project title is required"));
        if (body.containsKey("description")) p.setDescription(required(body, "description", "Project description is required"));
        if (body.containsKey("requirements")) p.setRequirements(str(body, "requirements", null));
        if (body.containsKey("technologies")) p.setTechnologies(str(body, "technologies", null));
        if (body.containsKey("features")) p.setFeatures(str(body, "features", null));
        if (body.containsKey("difficulty")) p.setDifficulty(str(body, "difficulty", p.getDifficulty()).toUpperCase(Locale.ROOT));
        if (body.containsKey("outcome")) p.setOutcome(str(body, "outcome", null));
        projectRepository.save(p);
        auditLogService.record("COURSE_PROJECT_UPDATED", actor, slug, "projectId=" + p.getId());
        return projectMap(p);
    }

    @Transactional
    public void deleteProject(String slug, Long projectId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseProject p = projectRepository.findById(projectId)
                .filter(x -> Objects.equals(x.getCourse().getId(), course.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found in this course"));
        projectRepository.delete(p);
        auditLogService.record("COURSE_PROJECT_DELETED", actor, slug, "projectId=" + projectId);
    }

    // ------------------------------------------------------------ resources

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listResources(String slug, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        return resourceRepository.findByCourseOrderByIdAsc(course).stream().map(this::resourceMap).toList();
    }

    @Transactional
    public Map<String, Object> createResource(String slug, Map<String, Object> body, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        String url = VideoUrlValidator.validateOptionalHttpUrl(required(body, "url", "Resource URL is required"), "Resource URL");
        CourseResource saved = resourceRepository.save(CourseResource.builder()
                .course(course)
                .title(required(body, "title", "Resource title is required"))
                .provider(str(body, "provider", "KodingTree"))
                .url(url)
                .type(str(body, "type", "GUIDE").toUpperCase(Locale.ROOT))
                .free(boolVal(body, "free", true))
                .description(str(body, "description", null))
                .build());
        auditLogService.record("COURSE_RESOURCE_CREATED", actor, slug, "resourceId=" + saved.getId());
        return resourceMap(saved);
    }

    @Transactional
    public Map<String, Object> updateResource(String slug, Long resourceId, Map<String, Object> body, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseResource r = resourceRepository.findById(resourceId)
                .filter(x -> Objects.equals(x.getCourse().getId(), course.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found in this course"));
        if (body.containsKey("title")) r.setTitle(required(body, "title", "Resource title is required"));
        if (body.containsKey("provider")) r.setProvider(str(body, "provider", r.getProvider()));
        if (body.containsKey("url")) {
            r.setUrl(VideoUrlValidator.validateOptionalHttpUrl(required(body, "url", "Resource URL is required"), "Resource URL"));
        }
        if (body.containsKey("type")) r.setType(str(body, "type", r.getType()).toUpperCase(Locale.ROOT));
        if (body.containsKey("free")) r.setFree(boolVal(body, "free", r.isFree()));
        if (body.containsKey("description")) r.setDescription(str(body, "description", null));
        resourceRepository.save(r);
        auditLogService.record("COURSE_RESOURCE_UPDATED", actor, slug, "resourceId=" + r.getId());
        return resourceMap(r);
    }

    @Transactional
    public void deleteResource(String slug, Long resourceId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        CourseResource r = resourceRepository.findById(resourceId)
                .filter(x -> Objects.equals(x.getCourse().getId(), course.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found in this course"));
        resourceRepository.delete(r);
        auditLogService.record("COURSE_RESOURCE_DELETED", actor, slug, "resourceId=" + resourceId);
    }

    // -------------------------------------------------------- announcements

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAnnouncements(String slug, String actor) {
        courseManagement.requireManageableCourse(slug, actor);
        return announcementRepository.findByCourseSlugOrderByCreatedAtDesc(slug).stream()
                .map(this::announcementMap).toList();
    }

    @Transactional
    public Map<String, Object> createAnnouncement(String slug, Map<String, Object> body, String actor) {
        User user = user(actor);
        if (!permissionService.effectivePermissions(user).isCanManageAnnouncements()) {
            throw new AccessDeniedException("You do not have permission to post announcements");
        }
        courseManagement.requireManageableCourse(slug, actor);
        Announcement saved = announcementRepository.save(Announcement.builder()
                .title(required(body, "title", "Title is required"))
                .body(required(body, "body", "Announcement body is required"))
                .audience("STUDENT")
                .author(actor)
                .courseSlug(slug)
                .build());
        auditLogService.record("COURSE_ANNOUNCEMENT_CREATED", actor, slug, "announcementId=" + saved.getId());
        return announcementMap(saved);
    }

    @Transactional
    public Map<String, Object> updateAnnouncement(String slug, Long id, Map<String, Object> body, String actor) {
        User user = user(actor);
        if (!permissionService.effectivePermissions(user).isCanManageAnnouncements()) {
            throw new AccessDeniedException("You do not have permission to update announcements");
        }
        courseManagement.requireManageableCourse(slug, actor);
        Announcement a = announcementRepository.findById(id)
                .filter(x -> slug.equals(x.getCourseSlug()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
        if (body.containsKey("title")) a.setTitle(required(body, "title", "Title is required"));
        if (body.containsKey("body")) a.setBody(required(body, "body", "Announcement body is required"));
        announcementRepository.save(a);
        auditLogService.record("COURSE_ANNOUNCEMENT_UPDATED", actor, slug, "announcementId=" + id);
        return announcementMap(a);
    }

    @Transactional
    public void deleteAnnouncement(String slug, Long id, String actor) {
        User user = user(actor);
        if (!permissionService.effectivePermissions(user).isCanManageAnnouncements()) {
            throw new AccessDeniedException("You do not have permission to delete announcements");
        }
        courseManagement.requireManageableCourse(slug, actor);
        Announcement a = announcementRepository.findById(id)
                .filter(x -> slug.equals(x.getCourseSlug()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
        announcementRepository.delete(a);
        auditLogService.record("COURSE_ANNOUNCEMENT_DELETED", actor, slug, "announcementId=" + id);
    }

    // -------------------------------------------------------------- cohorts

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCohorts(String slug, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        return cohortRepository.findByCourseOrderByCreatedAtDesc(course).stream()
                .map(this::cohortMap).toList();
    }

    @Transactional
    public Map<String, Object> createCohort(String slug, Map<String, Object> body, String actor) {
        User user = user(actor);
        if (!permissionService.effectivePermissions(user).isCanManageCohorts()) {
            throw new AccessDeniedException("You do not have permission to manage cohorts");
        }
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        String code = required(body, "code", "Cohort code is required").toUpperCase(Locale.ROOT);
        if (cohortRepository.existsByCourseAndCode(course, code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A cohort with this code already exists in this course");
        }
        int capacity = intVal(body, "capacity", 100);
        if (capacity <= 0) {
            throw new IllegalArgumentException("Cohort capacity must be greater than 0");
        }
        Cohort saved = cohortRepository.save(Cohort.builder()
                .course(course)
                .name(required(body, "name", "Cohort name is required"))
                .code(code)
                .trainer(user)
                .startDate(parseDate(body.get("startDate")))
                .endDate(parseDate(body.get("endDate")))
                .capacity(capacity)
                .status(str(body, "status", "UPCOMING").toUpperCase(Locale.ROOT))
                .build());
        auditLogService.record("COHORT_CREATED", actor, slug, "code=" + code);
        return cohortMap(saved);
    }

    @Transactional
    public Map<String, Object> updateCohort(String slug, Long cohortId, Map<String, Object> body, String actor) {
        User user = user(actor);
        if (!permissionService.effectivePermissions(user).isCanManageCohorts()) {
            throw new AccessDeniedException("You do not have permission to manage cohorts");
        }
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Cohort cohort = cohortRepository.findByIdAndCourse(cohortId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cohort not found"));
        if (body.containsKey("name")) cohort.setName(required(body, "name", "Cohort name is required"));
        if (body.containsKey("status")) cohort.setStatus(str(body, "status", cohort.getStatus()).toUpperCase(Locale.ROOT));
        if (body.containsKey("startDate")) cohort.setStartDate(parseDate(body.get("startDate")));
        if (body.containsKey("endDate")) cohort.setEndDate(parseDate(body.get("endDate")));
        if (body.containsKey("capacity")) {
            int capacity = intVal(body, "capacity", cohort.getCapacity() == null ? 100 : cohort.getCapacity());
            if (capacity <= 0) {
                throw new IllegalArgumentException("Cohort capacity must be greater than 0");
            }
            cohort.setCapacity(capacity);
        }
        cohortRepository.save(cohort);
        auditLogService.record("COHORT_UPDATED", actor, slug, "cohortId=" + cohortId);
        return cohortMap(cohort);
    }

    @Transactional
    public Map<String, Object> enrollStudentInCohort(String slug, Long cohortId, String identifier, String actor) {
        User user = user(actor);
        if (!permissionService.effectivePermissions(user).isCanManageCohorts()) {
            throw new AccessDeniedException("You do not have permission to manage cohorts");
        }
        Course course = courseManagement.requireManageableCourse(slug, actor);
        Cohort cohort = cohortRepository.findByIdAndCourse(cohortId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cohort not found"));
        String lookup = identifier == null ? "" : identifier.trim();
        if (lookup.isEmpty()) {
            throw new IllegalArgumentException("Student username or email is required");
        }
        User student = (lookup.contains("@")
                ? userRepository.findByEmailIgnoreCase(lookup)
                : userRepository.findByUsername(lookup))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        if (student.getRole() == null || !"STUDENT".equalsIgnoreCase(student.getRole().getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only student accounts can be added to cohorts");
        }
        if (student.getAccountStatus() != null && !"ACTIVE".equalsIgnoreCase(student.getAccountStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only active student accounts can be added to cohorts");
        }
        if (progressRepository.findByUserAndCourse(student, course).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student must be enrolled in the course before joining a cohort");
        }
        if (!cohortEnrollmentRepository.existsByCohortAndStudent(cohort, student)) {
            Integer capacity = cohort.getCapacity();
            if (capacity != null && capacity > 0 && cohortEnrollmentRepository.countByCohort(cohort) >= capacity) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This cohort has reached its maximum capacity");
            }
            cohortEnrollmentRepository.save(CohortEnrollment.builder().cohort(cohort).student(student).build());
        }
        auditLogService.record("COHORT_STUDENT_ADDED", actor, slug, "cohort=" + cohort.getCode() + ", student=" + student.getUsername());
        return cohortMap(cohort);
    }

    @Transactional
    public void removeStudentFromCohort(String slug, Long cohortId, Long studentId, String actor) {
        User user = user(actor);
        if (!permissionService.effectivePermissions(user).isCanManageCohorts()) {
            throw new AccessDeniedException("You do not have permission to manage cohorts");
        }
        Course course = courseManagement.requireManageableCourse(slug, actor);
        Cohort cohort = cohortRepository.findByIdAndCourse(cohortId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cohort not found"));
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        CohortEnrollment enrollment = cohortEnrollmentRepository.findByCohortAndStudent(cohort, student)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student is not in this cohort"));
        cohortEnrollmentRepository.delete(enrollment);
        auditLogService.record("COHORT_STUDENT_REMOVED", actor, slug, "cohort=" + cohort.getCode() + ", student=" + student.getUsername());
    }

    @Transactional
    public void deleteCohort(String slug, Long cohortId, String actor) {
        User user = user(actor);
        if (!permissionService.effectivePermissions(user).isCanManageCohorts()) {
            throw new AccessDeniedException("You do not have permission to manage cohorts");
        }
        Course course = courseManagement.requireManageableCourse(slug, actor);
        Cohort cohort = cohortRepository.findByIdAndCourse(cohortId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cohort not found"));
        cohort.setStatus("ARCHIVED");
        cohortRepository.save(cohort);
        auditLogService.record("COHORT_ARCHIVED", actor, slug, "cohortId=" + cohortId);
    }

    // -------------------------------------------------------------- helpers

    private Map<String, Object> lessonPreview(CourseLesson l) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", l.getId());
        out.put("moduleName", l.getModuleName());
        out.put("moduleOrder", l.getModuleOrder());
        out.put("lessonOrder", l.getLessonOrder());
        out.put("title", l.getTitle());
        out.put("description", l.getDescription());
        out.put("videoUrl", l.getVideoUrl());
        out.put("videoProvider", l.getVideoProvider());
        out.put("videoDurationSeconds", l.getVideoDurationSeconds());
        out.put("videoThumbnailUrl", l.getVideoThumbnailUrl());
        out.put("lessonContent", l.getLessonContent());
        out.put("codeExample", l.getCodeExample());
        out.put("exercise", l.getExercise());
        out.put("quiz", l.getQuiz());
        out.put("learningObjectives", l.getLearningObjectives());
        out.put("commonMistakes", l.getCommonMistakes());
        out.put("expectedOutput", l.getExpectedOutput());
        out.put("resources", l.getResources());
        out.put("estimatedMinutes", l.getEstimatedMinutes());
        return out;
    }

    private Map<String, Object> problemMap(CourseProblem p) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", p.getId());
        out.put("title", p.getTitle());
        out.put("statement", p.getStatement());
        out.put("description", p.getDescription());
        out.put("difficulty", p.getDifficulty());
        out.put("topic", p.getTopic());
        out.put("tags", p.getTags());
        out.put("expectedInput", p.getExpectedInput());
        out.put("expectedOutput", p.getExpectedOutput());
        out.put("exampleInput", p.getExampleInput());
        out.put("exampleOutput", p.getExampleOutput());
        out.put("explanation", p.getExplanation());
        out.put("constraints", p.getConstraintsText());
        out.put("starterCode", p.getStarterCode());
        out.put("solution", p.getSolution());
        out.put("xp", p.getXp());
        out.put("estimatedTimeMinutes", p.getEstimatedTimeMinutes());
        return out;
    }

    private Map<String, Object> projectMap(CourseProject p) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", p.getId());
        out.put("title", p.getTitle());
        out.put("description", p.getDescription());
        out.put("requirements", p.getRequirements());
        out.put("technologies", p.getTechnologies());
        out.put("features", p.getFeatures());
        out.put("difficulty", p.getDifficulty());
        out.put("outcome", p.getOutcome());
        return out;
    }

    private Map<String, Object> resourceMap(CourseResource r) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", r.getId());
        out.put("title", r.getTitle());
        out.put("provider", r.getProvider());
        out.put("url", r.getUrl());
        out.put("type", r.getType());
        out.put("free", r.isFree());
        out.put("description", r.getDescription());
        return out;
    }

    private Map<String, Object> announcementMap(Announcement a) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", a.getId());
        out.put("title", a.getTitle());
        out.put("body", a.getBody());
        out.put("audience", a.getAudience());
        out.put("author", a.getAuthor());
        out.put("courseSlug", a.getCourseSlug());
        out.put("createdAt", a.getCreatedAt());
        return out;
    }

    private Map<String, Object> cohortMap(Cohort c) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", c.getId());
        out.put("name", c.getName());
        out.put("code", c.getCode());
        out.put("status", c.getStatus());
        out.put("startDate", c.getStartDate());
        out.put("endDate", c.getEndDate());
        out.put("capacity", c.getCapacity());
        out.put("trainer", c.getTrainer() == null ? null : c.getTrainer().getUsername());
        out.put("enrolledCount", cohortEnrollmentRepository.countByCohort(c));
        out.put("students", cohortEnrollmentRepository.findByCohortOrderByEnrolledAtDesc(c).stream()
                .map(e -> {
                    Map<String, Object> s = new LinkedHashMap<>();
                    s.put("id", e.getStudent().getId());
                    s.put("username", e.getStudent().getUsername());
                    s.put("email", e.getStudent().getEmail());
                    return s;
                }).toList());
        return out;
    }

    private User user(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
    }

    private static String required(Map<String, Object> body, String key, String message) {
        String value = str(body, key, null);
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value;
    }

    private static String str(Map<String, Object> body, String key, String fallback) {
        if (body == null || body.get(key) == null) return fallback;
        String value = String.valueOf(body.get(key)).trim();
        return value.isEmpty() ? fallback : value;
    }

    private static Integer intVal(Map<String, Object> body, String key, Integer fallback) {
        if (body == null || body.get(key) == null) return fallback;
        String raw = String.valueOf(body.get(key)).trim();
        if (raw.isEmpty()) return fallback;
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(key + " must be a whole number");
        }
    }

    private static boolean boolVal(Map<String, Object> body, String key, boolean fallback) {
        if (body == null || body.get(key) == null) return fallback;
        Object raw = body.get(key);
        if (raw instanceof Boolean b) return b;
        return Boolean.parseBoolean(String.valueOf(raw));
    }

    private static LocalDate parseDate(Object raw) {
        if (raw == null || String.valueOf(raw).isBlank()) return null;
        return LocalDate.parse(String.valueOf(raw).trim());
    }
}
