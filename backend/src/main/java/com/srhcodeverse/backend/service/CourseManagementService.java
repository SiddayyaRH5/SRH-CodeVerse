package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.CourseAdminRequest;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseTrainerAssignment;
import com.srhcodeverse.backend.entity.TrainerPermission;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.repository.CourseTrainerAssignmentRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Course management backed by the existing Course entity.
 *
 * Ownership & assignment rules:
 * - A course can be managed by an Administrator, its owner ({@code Course.owner}),
 *   or any trainer explicitly assigned via {@code CourseTrainerAssignment}.
 * - Legacy courses with no owner are manageable only by administrators until
 *   explicitly assigned to a trainer.
 * - The acting user always comes from the authenticated principal.
 */
@Service
public class CourseManagementService {

    private static final int MAX_PAGE_SIZE = 50;

    private final CourseRepository courseRepository;
    private final CoursePricing pricing;
    private final UserRepository userRepository;
    private final CourseProgressRepository progressRepository;
    private final CourseTrainerAssignmentRepository assignmentRepository;
    private final TrainerPermissionService permissionService;
    private final AuditLogService auditLogService;
    @Autowired(required = false)
    private CacheInvalidationService cacheInvalidationService;

    public CourseManagementService(CourseRepository courseRepository,
                                   CoursePricing pricing,
                                   UserRepository userRepository,
                                   CourseProgressRepository progressRepository,
                                   CourseTrainerAssignmentRepository assignmentRepository,
                                   TrainerPermissionService permissionService,
                                   AuditLogService auditLogService) {
        this.courseRepository = courseRepository;
        this.pricing = pricing;
        this.userRepository = userRepository;
        this.progressRepository = progressRepository;
        this.assignmentRepository = assignmentRepository;
        this.permissionService = permissionService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Map<String, Object> create(CourseAdminRequest request, String actorUsername) {
        User actor = actor(actorUsername);
        boolean admin = isCourseAdmin(actor);
        TrainerPermission perms = permissionService.effectivePermissions(actor);
        if (!admin && !perms.isCanCreateCourses()) {
            throw new AccessDeniedException("You do not have permission to create courses");
        }
        String slug = request.slug().trim();
        if (courseRepository.findBySlug(slug).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A course with this slug already exists");
        }
        String safeThumbnail = VideoUrlValidator.validateOptionalHttpUrl(request.thumbnail(), "Thumbnail URL");
        boolean wantPublished = request.published() == null || request.published();
        boolean publishNow = wantPublished && (admin || perms.isCanPublishDirectly());
        String approvalStatus = admin
                ? "APPROVED"
                : (wantPublished && !perms.isCanPublishDirectly() ? "PENDING_REVIEW" : "APPROVED");

        Course course = Course.builder()
                .slug(slug)
                .title(request.title().trim())
                .shortDescription(request.shortDescription().trim())
                .detailedDescription(request.detailedDescription() == null ? "" : request.detailedDescription())
                .category(request.category().trim())
                .difficulty(request.difficulty() == null || request.difficulty().isBlank()
                        ? "BEGINNER" : request.difficulty().trim())
                .level(request.level() == null || request.level().isBlank()
                        ? "Beginner" : request.level().trim())
                .thumbnail(safeThumbnail)
                .instructor(request.instructor())
                .estimatedDurationMinutes(request.estimatedDurationMinutes())
                .language(request.language() == null || request.language().isBlank()
                        ? "English" : request.language().trim())
                .tags(request.tags())
                .learningObjectives(request.learningObjectives())
                .prerequisites(request.prerequisites())
                .skillsGained(request.skillsGained())
                .lessonCount(0)
                .problemCount(0)
                .published(publishNow)
                .approvalStatus(approvalStatus)
                .featuredPopular(admin && Boolean.TRUE.equals(request.featuredPopular()))
                .enrollmentEnabled(request.enrollmentEnabled() == null || request.enrollmentEnabled())
                .owner(actor)
                .archived(false)
                .build();
        applyPricing(course, request.courseType(), request.price(), request.currency());
        courseRepository.save(course);
        invalidateCourse(course.getSlug());
        auditLogService.record("COURSE_CREATED", actorUsername, course.getSlug(),
                "status=" + courseStatus(course) + ", approval=" + course.getApprovalStatus());
        return courseView(course);
    }

    @Transactional
    public Map<String, Object> update(String slug, CourseAdminRequest request, String actorUsername) {
        User actor = actor(actorUsername);
        boolean admin = isCourseAdmin(actor);
        TrainerPermission perms = permissionService.effectivePermissions(actor);
        Course course = ownedCourse(slug, actor);

        if (request.title() != null && !request.title().isBlank()) course.setTitle(request.title().trim());
        if (request.shortDescription() != null && !request.shortDescription().isBlank()) {
            course.setShortDescription(request.shortDescription().trim());
        }
        if (request.detailedDescription() != null) course.setDetailedDescription(request.detailedDescription());
        if (request.category() != null && !request.category().isBlank()) course.setCategory(request.category().trim());
        if (request.difficulty() != null && !request.difficulty().isBlank()) course.setDifficulty(request.difficulty().trim());
        if (request.level() != null && !request.level().isBlank()) course.setLevel(request.level().trim());
        if (request.thumbnail() != null) {
            course.setThumbnail(VideoUrlValidator.validateOptionalHttpUrl(request.thumbnail(), "Thumbnail URL"));
        }
        if (request.instructor() != null) course.setInstructor(request.instructor());
        if (request.estimatedDurationMinutes() != null) {
            course.setEstimatedDurationMinutes(request.estimatedDurationMinutes());
        }
        if (request.language() != null && !request.language().isBlank()) course.setLanguage(request.language().trim());
        if (request.tags() != null) course.setTags(request.tags());
        if (request.learningObjectives() != null) course.setLearningObjectives(request.learningObjectives());
        if (request.prerequisites() != null) course.setPrerequisites(request.prerequisites());
        if (request.skillsGained() != null) course.setSkillsGained(request.skillsGained());
        if (admin && request.featuredPopular() != null) course.setFeaturedPopular(request.featuredPopular());

        if (request.published() != null) {
            if (request.published() && Boolean.TRUE.equals(course.getArchived())) {
                throw new IllegalArgumentException("This course is archived. Restore it before publishing.");
            }
            if (request.published() && !admin && !perms.isCanPublishDirectly()) {
                course.setPublished(false);
                course.setApprovalStatus("PENDING_REVIEW");
            } else {
                course.setPublished(request.published());
                if (request.published() && admin) {
                    course.setApprovalStatus("APPROVED");
                }
            }
        }
        if (request.enrollmentEnabled() != null) course.setEnrollmentEnabled(request.enrollmentEnabled());
        if (request.courseType() != null || request.price() != null || request.currency() != null) {
            applyPricing(course, request.courseType(), request.price(), request.currency());
        }
        courseRepository.save(course);
        invalidateCourse(course.getSlug());
        auditLogService.record("COURSE_UPDATED", actorUsername, course.getSlug(),
                "status=" + courseStatus(course) + ", approval=" + course.getApprovalStatus());
        return courseView(course);
    }

    @Transactional
    public Map<String, Object> setPublished(String slug, boolean published, String actorUsername) {
        User actor = actor(actorUsername);
        boolean admin = isCourseAdmin(actor);
        TrainerPermission perms = permissionService.effectivePermissions(actor);
        Course course = ownedCourse(slug, actor);
        if (published && Boolean.TRUE.equals(course.getArchived())) {
            throw new IllegalArgumentException("This course is archived. Restore it before publishing.");
        }
        if (published && !admin && !perms.isCanPublishDirectly()) {
            course.setPublished(false);
            course.setApprovalStatus("PENDING_REVIEW");
            courseRepository.save(course);
            auditLogService.record("COURSE_SUBMITTED_FOR_REVIEW", actorUsername, course.getSlug(),
                    "Trainer does not have direct publish permission");
            return courseView(course);
        }
        course.setPublished(published);
        if (published && admin) {
            course.setApprovalStatus("APPROVED");
            course.setReviewedBy(actorUsername);
            course.setReviewedAt(LocalDateTime.now());
        }
        courseRepository.save(course);
        invalidateCourse(course.getSlug());
        auditLogService.record(published ? "COURSE_PUBLISHED" : "COURSE_UNPUBLISHED", actorUsername, course.getSlug(), null);
        return courseView(course);
    }

    @Transactional
    public Map<String, Object> setArchived(String slug, boolean archived, String actorUsername) {
        Course course = ownedCourse(slug, actor(actorUsername));
        course.setArchived(archived);
        if (archived) course.setPublished(false);
        courseRepository.save(course);
        invalidateCourse(course.getSlug());
        auditLogService.record(archived ? "COURSE_ARCHIVED" : "COURSE_RESTORED", actorUsername, course.getSlug(), null);
        return courseView(course);
    }

    /**
     * Soft delete: the course is archived instead of being removed, because course
     * rows are referenced by student progress, payments and certificates.
     */
    @Transactional
    public Map<String, Object> delete(String slug, String actorUsername) {
        Course course = ownedCourse(slug, actor(actorUsername));
        course.setArchived(true);
        course.setPublished(false);
        courseRepository.save(course);
        invalidateCourse(course.getSlug());
        auditLogService.record("COURSE_SOFT_DELETED", actorUsername, course.getSlug(), "Archived safely");
        Map<String, Object> out = courseView(course);
        out.put("action", "archived (soft delete)");
        return out;
    }

    private void invalidateCourse(String slug) {
        if (cacheInvalidationService != null) {
            cacheInvalidationService.invalidateCourse(slug);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listForActor(String actorUsername, String status, Integer page, Integer size) {
        User actor = actor(actorUsername);
        List<Course> courses = coursesManagedBy(actor);
        String filter = status == null || status.isBlank() ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ALL", "DRAFT", "PUBLISHED", "ARCHIVED", "PENDING_REVIEW", "REJECTED").contains(filter)) {
            throw new IllegalArgumentException("Status must be ALL, DRAFT, PUBLISHED, ARCHIVED, PENDING_REVIEW or REJECTED");
        }
        List<Course> filtered = courses.stream()
                .filter(course -> {
                    if ("ALL".equals(filter)) return true;
                    if ("PENDING_REVIEW".equals(filter) || "REJECTED".equals(filter)) {
                        return filter.equalsIgnoreCase(course.getApprovalStatus());
                    }
                    return filter.equals(courseStatus(course));
                })
                .toList();

        int safeSize = size == null ? Math.max(1, filtered.size()) : Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        int safePage = page == null ? 0 : Math.max(0, page);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());
        List<Map<String, Object>> items = filtered.subList(from, to).stream().map(this::courseView).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", filtered.size());
        out.put("page", safePage);
        out.put("size", safeSize);
        return out;
    }

    /** Returns every course an actor may manage (owned + assigned, or all for admins). */
    @Transactional(readOnly = true)
    public List<Course> coursesManagedBy(User actor) {
        if (isCourseAdmin(actor)) {
            return courseRepository.findAllByOrderByIdAsc();
        }
        Map<Long, Course> byId = new LinkedHashMap<>();
        for (Course c : courseRepository.findByOwnerOrderByIdAsc(actor)) {
            byId.put(c.getId(), c);
        }
        for (Course c : assignmentRepository.findCoursesByTrainer(actor)) {
            byId.putIfAbsent(c.getId(), c);
        }
        return List.copyOf(byId.values());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getForActor(String slug, String actorUsername) {
        return courseView(ownedCourse(slug, actor(actorUsername)));
    }

    /**
     * Locks the course row and verifies the actor may manage it.
     */
    @Transactional
    public Course requireManageableCourseForUpdate(String slug, String actorUsername) {
        User actor = actor(actorUsername);
        Course course = courseRepository.findBySlugForUpdate(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        assertCanManage(course, actor);
        return course;
    }

    /** Read-only ownership/assignment check for course-scoped trainer views. */
    @Transactional(readOnly = true)
    public Course requireManageableCourse(String slug, String actorUsername) {
        return ownedCourse(slug, actor(actorUsername));
    }

    public boolean canManageCourse(Course course, User actor) {
        if (isCourseAdmin(actor)) return true;
        if (course.getOwner() != null && Objects.equals(course.getOwner().getId(), actor.getId())) {
            return true;
        }
        return assignmentRepository.existsByCourseAndTrainer(course, actor);
    }

    public Map<String, Object> courseView(Course course) {
        Set<String> assigned = new LinkedHashSet<>();
        for (CourseTrainerAssignment cta : assignmentRepository.findByCourseOrderByAssignedAtAsc(course)) {
            if (cta.getTrainer() != null) {
                assigned.add(cta.getTrainer().getUsername());
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", course.getId());
        out.put("slug", course.getSlug());
        out.put("title", course.getTitle());
        out.put("shortDescription", course.getShortDescription());
        out.put("detailedDescription", course.getDetailedDescription());
        out.put("category", course.getCategory());
        out.put("difficulty", course.getDifficulty());
        out.put("level", course.getLevel());
        out.put("thumbnail", pricing.thumbnail(course));
        out.put("instructor", pricing.instructor(course));
        out.put("estimatedDurationMinutes", course.getEstimatedDurationMinutes());
        out.put("lessonCount", course.getLessonCount());
        out.put("problemCount", course.getProblemCount());
        out.put("learningObjectives", course.getLearningObjectives());
        out.put("prerequisites", course.getPrerequisites());
        out.put("skillsGained", course.getSkillsGained());
        out.put("language", course.getLanguage() == null ? "English" : course.getLanguage());
        out.put("tags", course.getTags());
        out.put("approvalStatus", course.getApprovalStatus() == null ? "APPROVED" : course.getApprovalStatus());
        out.put("reviewNote", course.getReviewNote());
        out.put("reviewedBy", course.getReviewedBy());
        out.put("reviewedAt", course.getReviewedAt());
        out.put("featuredPopular", Boolean.TRUE.equals(course.getFeaturedPopular()));
        out.put("courseType", pricing.type(course));
        out.put("price", pricing.price(course));
        out.put("currency", pricing.currency(course));
        out.put("published", pricing.published(course));
        out.put("enrollmentEnabled", pricing.enrollmentEnabled(course));
        out.put("archived", Boolean.TRUE.equals(course.getArchived()));
        out.put("status", courseStatus(course));
        out.put("owner", course.getOwner() == null ? null : course.getOwner().getUsername());
        out.put("assignedTrainers", assigned);
        out.put("enrolledStudents", progressRepository.countByCourse(course));
        return out;
    }

    private Course ownedCourse(String slug, User actor) {
        Course course = courseRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        assertCanManage(course, actor);
        return course;
    }

    private void assertCanManage(Course course, User actor) {
        if (!canManageCourse(course, actor)) {
            throw new AccessDeniedException("You do not have access to this course");
        }
    }

    private User actor(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
    }

    private boolean isCourseAdmin(User user) {
        return TrainerPermissionService.isAdminRole(user);
    }

    private String courseStatus(Course course) {
        if (Boolean.TRUE.equals(course.getArchived())) return "ARCHIVED";
        return pricing.published(course) ? "PUBLISHED" : "DRAFT";
    }

    private void applyPricing(Course course, String type, BigDecimal price, String currency) {
        String resolvedType = type == null || type.isBlank() ? pricing.type(course) : type.trim().toUpperCase();
        if (!"FREE".equals(resolvedType) && !"PAID".equals(resolvedType)) {
            throw new IllegalArgumentException("courseType must be FREE or PAID");
        }
        if ("PAID".equals(resolvedType) && (price == null || price.signum() <= 0)) {
            throw new IllegalArgumentException("A PAID course requires a positive price");
        }
        course.setCourseType(resolvedType);
        course.setPrice("PAID".equals(resolvedType) ? price : BigDecimal.ZERO);
        course.setCurrency(currency == null || currency.isBlank() ? "INR" : currency.trim().toUpperCase());
    }
}
