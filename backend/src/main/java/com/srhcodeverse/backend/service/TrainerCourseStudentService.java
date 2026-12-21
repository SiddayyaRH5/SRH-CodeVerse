package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.EnrollStudentRequest;
import com.srhcodeverse.backend.dto.TrainerCourseStudentsResponse;
import com.srhcodeverse.backend.dto.TrainerStudentProgressResponse;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.IssuedCertificateRepository;
import com.srhcodeverse.backend.repository.PaymentOrderRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Course-scoped student management for trainers.
 *
 * Enrollment is the existing CourseProgress row (unique user+course); no second
 * enrollment system is introduced. Every method resolves the course through
 * CourseManagementService, so ownership/admin rules from Phase B apply.
 */
@Service
public class TrainerCourseStudentService {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> STATUSES =
            Set.of("ALL", "NOT_STARTED", "IN_PROGRESS", "COMPLETED", "RECENTLY_ACTIVE", "INACTIVE");
    private static final Set<String> SORTS =
            Set.of("username_asc", "username_desc", "progress_asc", "progress_desc", "recent");
    /** Recently active = progress updated within 7 days; inactive = no update for 30+ days. */
    private static final int RECENT_DAYS = 7;
    private static final int INACTIVE_DAYS = 30;

    private final CourseManagementService courseManagement;
    private final CourseProgressRepository progressRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseProgressCalculator calculator;
    private final UserRepository userRepository;
    private final PaymentOrderRepository paymentOrderRepository;
    private final IssuedCertificateRepository issuedCertificateRepository;
    private final CoursePricing pricing;
    private final TrainerPermissionService permissionService;

    public TrainerCourseStudentService(CourseManagementService courseManagement,
                                       CourseProgressRepository progressRepository,
                                       CourseLessonRepository lessonRepository,
                                       CourseProgressCalculator calculator,
                                       UserRepository userRepository,
                                       PaymentOrderRepository paymentOrderRepository,
                                       IssuedCertificateRepository issuedCertificateRepository,
                                       CoursePricing pricing,
                                       TrainerPermissionService permissionService) {
        this.courseManagement = courseManagement;
        this.progressRepository = progressRepository;
        this.lessonRepository = lessonRepository;
        this.calculator = calculator;
        this.userRepository = userRepository;
        this.paymentOrderRepository = paymentOrderRepository;
        this.issuedCertificateRepository = issuedCertificateRepository;
        this.pricing = pricing;
        this.permissionService = permissionService;
    }

    // ------------------------------------------------------------- directory

    @Transactional(readOnly = true)
    public TrainerCourseStudentsResponse listStudents(String slug, String actor, int page, int size,
                                                      String search, String status, String sort) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        List<CourseLesson> lessons = lessonsOf(course);
        Map<Long, CourseLesson> lessonById = lessons.stream()
                .collect(Collectors.toMap(CourseLesson::getId, lesson -> lesson));

        List<StudentRow> rows = progressRepository.findByCourse(course).stream()
                .map(progress -> row(progress, lessons, lessonById))
                .sorted(rowOrder("username_asc"))
                .toList();
        TrainerCourseStudentsResponse.Stats stats = stats(rows);

        String normalizedStatus = normalize(status, "ALL", STATUSES,
                "status must be ALL, NOT_STARTED, IN_PROGRESS, COMPLETED, RECENTLY_ACTIVE or INACTIVE");
        String normalizedSort = normalize(sort, "username_asc", SORTS,
                "sort must be username_asc, username_desc, progress_asc, progress_desc or recent");
        String term = search == null ? "" : search.trim().toLowerCase();

        List<StudentRow> filtered = rows.stream()
                .filter(row -> term.isEmpty()
                        || row.username().toLowerCase().contains(term)
                        || (row.email() != null && row.email().toLowerCase().contains(term)))
                .filter(row -> matchesStatus(row, normalizedStatus))
                .sorted(rowOrder(normalizedSort))
                .toList();

        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        int safePage = Math.max(0, page);
        int totalPages = (int) Math.ceil(filtered.size() / (double) safeSize);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());

        return new TrainerCourseStudentsResponse(
                filtered.subList(from, to).stream().map(this::toDto).toList(),
                safePage, safeSize, filtered.size(), totalPages, stats);
    }

    // -------------------------------------------------------- student progress

    @Transactional(readOnly = true)
    public TrainerStudentProgressResponse getStudentProgress(String slug, Long studentId, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        CourseProgress progress = progressRepository.findByUserAndCourse(student, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Student is not enrolled in this course"));

        List<CourseLesson> lessons = lessonsOf(course);
        CourseProgressCalculator.ProgressSummary summary = calculator.summarize(lessons, progress);

        Map<String, TrainerStudentProgressResponse.ModuleProgress> modules = new LinkedHashMap<>();
        for (CourseLesson lesson : lessons) {
            String moduleName = lesson.getModuleName() == null || lesson.getModuleName().isBlank()
                    ? "Module " + ((lesson.getModuleOrder() == null ? 0 : lesson.getModuleOrder()) + 1)
                    : lesson.getModuleName();
            int moduleOrder = lesson.getModuleOrder() == null ? 0 : lesson.getModuleOrder();
            String key = moduleOrder + "|" + moduleName;
            TrainerStudentProgressResponse.ModuleProgress module = modules.computeIfAbsent(key,
                    ignored -> new TrainerStudentProgressResponse.ModuleProgress(
                            lesson.getModule() == null ? null : lesson.getModule().getId(),
                            moduleName, moduleOrder, new ArrayList<>()));
            module.lessons().add(new TrainerStudentProgressResponse.LessonProgress(
                    lesson.getId(),
                    lesson.getTitle(),
                    lesson.getLessonOrder() == null ? 0 : lesson.getLessonOrder(),
                    summary.completedLessonIds().contains(lesson.getId()),
                    Objects.equals(lesson.getId(), progress.getCurrentLessonId()),
                    lesson.getEstimatedMinutes()));
        }

        return new TrainerStudentProgressResponse(
                new TrainerStudentProgressResponse.StudentInfo(student.getId(), student.getUsername(),
                        student.getEmail(), student.getCreatedAt()),
                new TrainerStudentProgressResponse.EnrollmentInfo(true, null, progress.getXpEarned(),
                        progress.getCurrentLessonId(), progress.getUpdatedAt()),
                new TrainerStudentProgressResponse.ProgressOverview(summary.totalLessons(),
                        summary.completedLessons(), summary.remainingLessons(), summary.progressPercent(),
                        summary.status()),
                new ArrayList<>(modules.values()));
    }

    // ------------------------------------------------------------- enrollment

    @Transactional
    public TrainerCourseStudentsResponse.StudentRow enrollStudent(String slug, EnrollStudentRequest request,
                                                                  String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        User trainer = userRepository.findByUsername(actor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        String identifier = request.identifier().trim();
        User student = (identifier.contains("@")
                ? userRepository.findByEmailIgnoreCase(identifier)
                : userRepository.findByUsername(identifier))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student account not found"));

        if (Objects.equals(student.getId(), trainer.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot enroll yourself as a student");
        }
        if (student.getRole() == null || !"STUDENT".equalsIgnoreCase(student.getRole().getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only student accounts can be enrolled");
        }
        if (student.getAccountStatus() != null && !"ACTIVE".equalsIgnoreCase(student.getAccountStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only active student accounts can be enrolled");
        }
        if (Boolean.TRUE.equals(course.getArchived())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived courses cannot receive students");
        }
        if (progressRepository.findByUserAndCourse(student, course).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student is already enrolled in this course");
        }
        // Never grant paid-course access without an existing payment record.
        if (pricing.isPaid(course) && !paymentOrderRepository.existsByUserAndCourse(student, course)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This is a paid course. The student must complete payment before enrollment.");
        }

        List<CourseLesson> lessons = lessonsOf(course);
        CourseProgress progress = progressRepository.save(CourseProgress.builder()
                .user(student)
                .course(course)
                .completedLessonIds("")
                .currentLessonId(lessons.isEmpty() ? null : lessons.get(0).getId())
                .xpEarned(0)
                .build());
        Map<Long, CourseLesson> lessonById = lessons.stream()
                .collect(Collectors.toMap(CourseLesson::getId, lesson -> lesson));
        return toDto(row(progress, lessons, lessonById));
    }

    /**
     * Removes an enrollment only when it has no learning, payment or certificate
     * records. Anything else is blocked so history is never silently destroyed.
     */
    @Transactional
    public void removeStudent(String slug, Long studentId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        CourseProgress progress = progressRepository.findByUserAndCourse(student, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Student is not enrolled in this course"));

        CourseProgressCalculator.ProgressSummary summary = calculator.summarize(lessonsOf(course), progress);
        boolean hasPayment = paymentOrderRepository.existsByUserAndCourse(student, course);
        boolean hasCertificate = issuedCertificateRepository.findByUserOrderByIssuedAtDesc(student).stream()
                .anyMatch(certificate -> certificate.getDefinition() != null
                        && referencesCourse(certificate.getDefinition().getRequiredCourseSlugs(), course.getSlug()));
        int xp = progress.getXpEarned() == null ? 0 : progress.getXpEarned();

        if (summary.completedLessons() > 0 || xp > 0 || hasPayment || hasCertificate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This enrollment has learning, payment or certificate records and cannot be removed. "
                            + "The historical records are preserved.");
        }
        progressRepository.delete(progress);
    }

    // ------------------------------------------------------------------ export

    @Transactional(readOnly = true)
    public String exportCsv(String slug, String actor) {
        User actorUser = userRepository.findByUsername(actor)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
        if (!permissionService.effectivePermissions(actorUser).isCanExportStudents()) {
            throw new AccessDeniedException("You do not have permission to export student data");
        }
        Course course = courseManagement.requireManageableCourse(slug, actor);
        List<CourseLesson> lessons = lessonsOf(course);
        Map<Long, CourseLesson> lessonById = lessons.stream()
                .collect(Collectors.toMap(CourseLesson::getId, lesson -> lesson));
        List<StudentRow> rows = progressRepository.findByCourse(course).stream()
                .map(progress -> row(progress, lessons, lessonById))
                .sorted(rowOrder("username_asc"))
                .toList();

        StringBuilder csv = new StringBuilder(
                "Username,Email,CompletedLessons,TotalLessons,ProgressPercent,Status,LastProgressUpdate\n");
        for (StudentRow row : rows) {
            csv.append(csvCell(row.username())).append(',')
                    .append(csvCell(row.email())).append(',')
                    .append(row.completedLessons()).append(',')
                    .append(row.totalLessons()).append(',')
                    .append(row.progressPercent()).append(',')
                    .append(csvCell(row.status())).append(',')
                    .append(csvCell(row.lastProgressAt() == null ? "" : row.lastProgressAt().toString()))
                    .append('\n');
        }
        return csv.toString();
    }

    // ---------------------------------------------------------------- helpers

    private List<CourseLesson> lessonsOf(Course course) {
        return lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course);
    }

    private StudentRow row(CourseProgress progress, List<CourseLesson> lessons,
                           Map<Long, CourseLesson> lessonById) {
        CourseProgressCalculator.ProgressSummary summary = calculator.summarize(lessons, progress);
        CourseLesson current = progress.getCurrentLessonId() == null
                ? null : lessonById.get(progress.getCurrentLessonId());
        return new StudentRow(progress.getUser().getId(), progress.getUser().getUsername(),
                progress.getUser().getEmail(), summary.completedLessons(), summary.totalLessons(),
                summary.progressPercent(), summary.status(), progress.getCurrentLessonId(),
                current == null ? null : current.getTitle(), progress.getUpdatedAt(), progress.getXpEarned());
    }

    private TrainerCourseStudentsResponse.Stats stats(List<StudentRow> rows) {
        long total = rows.size();
        long completed = rows.stream().filter(row -> "COMPLETED".equals(row.status())).count();
        long notStarted = rows.stream().filter(row -> row.completedLessons() == 0).count();
        int average = rows.isEmpty() ? 0
                : (int) Math.round(rows.stream().mapToInt(StudentRow::progressPercent).average().orElse(0));
        return new TrainerCourseStudentsResponse.Stats(total, total - notStarted, completed, notStarted, average);
    }

    private boolean matchesStatus(StudentRow row, String status) {
        LocalDateTime now = LocalDateTime.now();
        return switch (status) {
            case "ALL" -> true;
            case "NOT_STARTED" -> "NOT_STARTED".equals(row.status()) || "NO_CURRICULUM".equals(row.status());
            case "IN_PROGRESS" -> "IN_PROGRESS".equals(row.status());
            case "COMPLETED" -> "COMPLETED".equals(row.status());
            case "RECENTLY_ACTIVE" -> row.lastProgressAt() != null
                    && row.lastProgressAt().isAfter(now.minusDays(RECENT_DAYS));
            case "INACTIVE" -> row.lastProgressAt() == null
                    || row.lastProgressAt().isBefore(now.minusDays(INACTIVE_DAYS));
            default -> false;
        };
    }

    private Comparator<StudentRow> rowOrder(String sort) {
        return switch (sort) {
            case "username_desc" -> Comparator.comparing(StudentRow::username, String.CASE_INSENSITIVE_ORDER).reversed();
            case "progress_asc" -> Comparator.comparingInt(StudentRow::progressPercent);
            case "progress_desc" -> Comparator.comparingInt(StudentRow::progressPercent).reversed();
            case "recent" -> Comparator.comparing(StudentRow::lastProgressAt,
                    Comparator.nullsLast(Comparator.reverseOrder()));
            default -> Comparator.comparing(StudentRow::username, String.CASE_INSENSITIVE_ORDER);
        };
    }

    private String normalize(String value, String fallback, Set<String> allowed, String message) {
        String normalized = value == null || value.isBlank() ? fallback : value.trim().toUpperCase();
        if (!allowed.contains(normalized)) {
            throw new IllegalArgumentException(message);
        }
        return normalized;
    }

    private TrainerCourseStudentsResponse.StudentRow toDto(StudentRow row) {
        return new TrainerCourseStudentsResponse.StudentRow(row.id(), row.username(), row.email(),
                row.completedLessons(), row.totalLessons(), row.progressPercent(), row.status(),
                row.currentLessonId(), row.currentLessonTitle(), row.lastProgressAt(), row.xpEarned());
    }

    private boolean referencesCourse(String courseSlugs, String slug) {
        if (courseSlugs == null || courseSlugs.isBlank() || slug == null) {
            return false;
        }
        return java.util.Arrays.stream(courseSlugs.split(","))
                .map(String::trim)
                .anyMatch(value -> value.equalsIgnoreCase(slug));
    }

    /** Escapes CSV and neutralizes spreadsheet formula injection. */
    private String csvCell(String value) {
        if (value == null) {
            return "";
        }
        String cell = value;
        if (!cell.isEmpty() && "=+-@\t\r".indexOf(cell.charAt(0)) >= 0) {
            cell = "'" + cell;
        }
        if (cell.contains(",") || cell.contains("\"") || cell.contains("\n") || cell.contains("\r")) {
            cell = "\"" + cell.replace("\"", "\"\"") + "\"";
        }
        return cell;
    }

    private record StudentRow(Long id, String username, String email, int completedLessons, int totalLessons,
                              int progressPercent, String status, Long currentLessonId,
                              String currentLessonTitle, LocalDateTime lastProgressAt, Integer xpEarned) {
    }
}
