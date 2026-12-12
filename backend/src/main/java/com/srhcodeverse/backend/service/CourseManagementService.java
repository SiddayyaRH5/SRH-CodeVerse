package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.CourseAdminRequest;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Trainer course management backed by the existing Course entity.
 *
 * Ownership rules:
 * - A course is owned by the trainer who created it ({@code Course.owner}).
 * - Legacy courses with no owner are manageable only by administrators; they are
 *   never assigned to a trainer automatically.
 * - The owner always comes from the authenticated principal, never from the request.
 * - Administrators keep full management access.
 */
@Service
public class CourseManagementService {

    private static final int MAX_PAGE_SIZE = 50;

    private final CourseRepository courseRepository;
    private final CoursePricing pricing;
    private final UserRepository userRepository;
    private final CourseProgressRepository progressRepository;

    public CourseManagementService(CourseRepository courseRepository, CoursePricing pricing,
                                   UserRepository userRepository, CourseProgressRepository progressRepository) {
        this.courseRepository = courseRepository;
        this.pricing = pricing;
        this.userRepository = userRepository;
        this.progressRepository = progressRepository;
    }

    @Transactional
    public Map<String, Object> create(CourseAdminRequest request, String actorUsername) {
        User actor = actor(actorUsername);
        if (courseRepository.findBySlug(request.slug()).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A course with this slug already exists");
        Course course = Course.builder()
                .slug(request.slug().trim())
                .title(request.title().trim())
                .shortDescription(request.shortDescription().trim())
                .detailedDescription(request.detailedDescription() == null ? "" : request.detailedDescription())
                .category(request.category().trim())
                .difficulty(request.difficulty() == null || request.difficulty().isBlank()
                        ? "BEGINNER" : request.difficulty().trim())
                .level(request.level() == null || request.level().isBlank()
                        ? "Beginner" : request.level().trim())
                .thumbnail(request.thumbnail())
                .instructor(request.instructor())
                .estimatedDurationMinutes(request.estimatedDurationMinutes())
                .lessonCount(0)
                .problemCount(0)
                .published(request.published() == null || request.published())
                .enrollmentEnabled(request.enrollmentEnabled() == null || request.enrollmentEnabled())
                .owner(actor)
                .archived(false)
                .build();
        applyPricing(course, request.courseType(), request.price(), request.currency());
        courseRepository.save(course);
        return courseView(course);
    }

    @Transactional
    public Map<String, Object> update(String slug, CourseAdminRequest request, String actorUsername) {
        Course course = ownedCourse(slug, actor(actorUsername));
        if (request.title() != null && !request.title().isBlank()) course.setTitle(request.title().trim());
        if (request.shortDescription() != null && !request.shortDescription().isBlank())
            course.setShortDescription(request.shortDescription().trim());
        if (request.detailedDescription() != null) course.setDetailedDescription(request.detailedDescription());
        if (request.category() != null && !request.category().isBlank()) course.setCategory(request.category().trim());
        if (request.difficulty() != null && !request.difficulty().isBlank()) course.setDifficulty(request.difficulty().trim());
        if (request.level() != null && !request.level().isBlank()) course.setLevel(request.level().trim());
        if (request.thumbnail() != null) course.setThumbnail(request.thumbnail());
        if (request.instructor() != null) course.setInstructor(request.instructor());
        if (request.estimatedDurationMinutes() != null)
            course.setEstimatedDurationMinutes(request.estimatedDurationMinutes());
        if (request.published() != null) {
            if (request.published() && Boolean.TRUE.equals(course.getArchived()))
                throw new IllegalArgumentException("This course is archived. Restore it before publishing.");
            course.setPublished(request.published());
        }
        if (request.enrollmentEnabled() != null) course.setEnrollmentEnabled(request.enrollmentEnabled());
        if (request.courseType() != null || request.price() != null || request.currency() != null)
            applyPricing(course, request.courseType(), request.price(), request.currency());
        courseRepository.save(course);
        return courseView(course);
    }

    @Transactional
    public Map<String, Object> setPublished(String slug, boolean published, String actorUsername) {
        Course course = ownedCourse(slug, actor(actorUsername));
        if (published && Boolean.TRUE.equals(course.getArchived()))
            throw new IllegalArgumentException("This course is archived. Restore it before publishing.");
        course.setPublished(published);
        courseRepository.save(course);
        return courseView(course);
    }

    @Transactional
    public Map<String, Object> setArchived(String slug, boolean archived, String actorUsername) {
        Course course = ownedCourse(slug, actor(actorUsername));
        course.setArchived(archived);
        if (archived) course.setPublished(false);
        courseRepository.save(course);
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
        Map<String, Object> out = courseView(course);
        out.put("action", "archived (soft delete)");
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listForActor(String actorUsername, String status, Integer page, Integer size) {
        User actor = actor(actorUsername);
        List<Course> courses = isCourseAdmin(actor)
                ? courseRepository.findAllByOrderByIdAsc()
                : courseRepository.findByOwnerOrderByIdAsc(actor);
        String filter = status == null || status.isBlank() ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ALL", "DRAFT", "PUBLISHED", "ARCHIVED").contains(filter))
            throw new IllegalArgumentException("Status must be ALL, DRAFT, PUBLISHED or ARCHIVED");
        List<Course> filtered = courses.stream()
                .filter(course -> "ALL".equals(filter) || filter.equals(courseStatus(course)))
                .toList();

        int safeSize = size == null ? filtered.size() : Math.max(1, Math.min(size, MAX_PAGE_SIZE));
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

    @Transactional(readOnly = true)
    public Map<String, Object> getForActor(String slug, String actorUsername) {
        return courseView(ownedCourse(slug, actor(actorUsername)));
    }

    /**
     * Locks the course row and verifies the actor may manage it. Used by the
     * curriculum service so every curriculum operation is ownership-checked and
     * serialized against concurrent edits.
     */
    @Transactional
    public Course requireManageableCourseForUpdate(String slug, String actorUsername) {
        User actor = actor(actorUsername);
        Course course = courseRepository.findBySlugForUpdate(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        assertCanManage(course, actor);
        return course;
    }

    /** Read-only ownership check for course-scoped trainer views. */
    @Transactional(readOnly = true)
    public Course requireManageableCourse(String slug, String actorUsername) {
        return ownedCourse(slug, actor(actorUsername));
    }

    private Course ownedCourse(String slug, User actor) {
        Course course = courseRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        assertCanManage(course, actor);
        return course;
    }

    private void assertCanManage(Course course, User actor) {
        if (isCourseAdmin(actor)) return;
        if (course.getOwner() == null || !Objects.equals(course.getOwner().getId(), actor.getId())) {
            throw new AccessDeniedException("You do not have access to this course");
        }
    }

    private User actor(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
    }

    private boolean isCourseAdmin(User user) {
        String role = user.getRole() == null || user.getRole().getName() == null
                ? "" : user.getRole().getName().trim().toUpperCase(Locale.ROOT);
        return "ADMIN".equals(role) || "ORG_ADMIN".equals(role) || "SUPER_ADMIN".equals(role);
    }

    private String courseStatus(Course course) {
        if (Boolean.TRUE.equals(course.getArchived())) return "ARCHIVED";
        return pricing.published(course) ? "PUBLISHED" : "DRAFT";
    }

    private void applyPricing(Course course, String type, BigDecimal price, String currency) {
        String resolvedType = type == null || type.isBlank() ? pricing.type(course) : type.trim().toUpperCase();
        if (!"FREE".equals(resolvedType) && !"PAID".equals(resolvedType))
            throw new IllegalArgumentException("courseType must be FREE or PAID");
        if ("PAID".equals(resolvedType) && (price == null || price.signum() <= 0))
            throw new IllegalArgumentException("A PAID course requires a positive price");
        course.setCourseType(resolvedType);
        course.setPrice("PAID".equals(resolvedType) ? price : BigDecimal.ZERO);
        course.setCurrency(currency == null || currency.isBlank() ? "INR" : currency.trim().toUpperCase());
    }

    private Map<String, Object> courseView(Course course) {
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
        out.put("courseType", pricing.type(course));
        out.put("price", pricing.price(course));
        out.put("currency", pricing.currency(course));
        out.put("published", pricing.published(course));
        out.put("enrollmentEnabled", pricing.enrollmentEnabled(course));
        out.put("archived", Boolean.TRUE.equals(course.getArchived()));
        out.put("status", courseStatus(course));
        out.put("owner", course.getOwner() == null ? null : course.getOwner().getUsername());
        out.put("enrolledStudents", progressRepository.countByCourse(course));
        return out;
    }
}
