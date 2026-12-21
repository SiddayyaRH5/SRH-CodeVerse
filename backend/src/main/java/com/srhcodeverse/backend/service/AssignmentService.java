package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.AssignmentRequest;
import com.srhcodeverse.backend.dto.AssignmentSubmissionRequest;
import com.srhcodeverse.backend.dto.AssignmentSubmissionResponse;
import com.srhcodeverse.backend.dto.GradeSubmissionRequest;
import com.srhcodeverse.backend.dto.StudentAssignmentResponse;
import com.srhcodeverse.backend.dto.TrainerAssignmentResponse;
import com.srhcodeverse.backend.entity.Assignment;
import com.srhcodeverse.backend.entity.AssignmentGradeRecord;
import com.srhcodeverse.backend.entity.AssignmentSubmission;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.AssignmentGradeRecordRepository;
import com.srhcodeverse.backend.repository.AssignmentRepository;
import com.srhcodeverse.backend.repository.AssignmentSubmissionRepository;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Assignment authoring (trainers) and submission/grading (trainers + students).
 *
 * Reuses the Phase B ownership rules and the existing CourseProgress enrollment.
 * The problem-based Submission entity cannot represent text/link assignment work,
 * so assignment attempts live in their own tables (like CertificateAttempt does).
 */
@Service
public class AssignmentService {

    private static final Set<String> SUBMISSION_TYPES = Set.of("TEXT", "CODE", "LINK");

    private final CourseManagementService courseManagement;
    private final CourseRepository courseRepository;
    private final CourseProgressRepository progressRepository;
    private final CourseLessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final AssignmentGradeRecordRepository gradeRepository;
    private final NotificationService notificationService;

    public AssignmentService(CourseManagementService courseManagement, CourseRepository courseRepository,
                             CourseProgressRepository progressRepository, CourseLessonRepository lessonRepository,
                             UserRepository userRepository, AssignmentRepository assignmentRepository,
                             AssignmentSubmissionRepository submissionRepository,
                             AssignmentGradeRecordRepository gradeRepository,
                             NotificationService notificationService) {
        this.courseManagement = courseManagement;
        this.courseRepository = courseRepository;
        this.progressRepository = progressRepository;
        this.lessonRepository = lessonRepository;
        this.userRepository = userRepository;
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.gradeRepository = gradeRepository;
        this.notificationService = notificationService;
    }

    // ------------------------------------------------------------- trainer

    @Transactional(readOnly = true)
    public List<TrainerAssignmentResponse> listTrainerAssignments(String slug, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        return assignmentRepository.findByCourseOrderByCreatedAtDesc(course).stream()
                .map(this::trainerView).toList();
    }

    @Transactional(readOnly = true)
    public TrainerAssignmentResponse getTrainerAssignment(String slug, Long assignmentId, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        return trainerView(assignmentOf(course, assignmentId));
    }

    @Transactional
    public TrainerAssignmentResponse createAssignment(String slug, AssignmentRequest request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        User trainer = user(actor);
        validate(request);
        Assignment assignment = Assignment.builder()
                .course(course)
                .lesson(lessonOf(course, request.lessonId()))
                .title(request.title().trim())
                .description(request.description().trim())
                .instructions(trimToNull(request.instructions()))
                .maxMarks(request.maxMarks())
                .passingMarks(request.passingMarks())
                .startAt(request.startAt())
                .dueAt(request.dueAt())
                .lateSubmissionAllowed(Boolean.TRUE.equals(request.lateSubmissionAllowed()))
                .allowedSubmissionTypes(normalizeTypes(request.allowedSubmissionTypes()))
                .resourceReferences(trimToNull(request.resourceReferences()))
                .maxAttempts(request.maxAttempts() == null ? 1 : request.maxAttempts())
                .createdBy(trainer)
                .status(Assignment.Status.DRAFT)
                .build();
        assignmentRepository.save(assignment);
        return trainerView(assignment);
    }

    @Transactional
    public TrainerAssignmentResponse updateAssignment(String slug, Long assignmentId,
                                                      AssignmentRequest request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assignment assignment = assignmentOf(course, assignmentId);
        if (assignment.getStatus() == Assignment.Status.ARCHIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived assignments cannot be edited");
        }
        validate(request);
        LocalDateTime previousDue = assignment.getDueAt();
        assignment.setLesson(lessonOf(course, request.lessonId()));
        assignment.setTitle(request.title().trim());
        assignment.setDescription(request.description().trim());
        assignment.setInstructions(trimToNull(request.instructions()));
        assignment.setMaxMarks(request.maxMarks());
        assignment.setPassingMarks(request.passingMarks());
        assignment.setStartAt(request.startAt());
        assignment.setDueAt(request.dueAt());
        assignment.setLateSubmissionAllowed(Boolean.TRUE.equals(request.lateSubmissionAllowed()));
        assignment.setAllowedSubmissionTypes(normalizeTypes(request.allowedSubmissionTypes()));
        assignment.setResourceReferences(trimToNull(request.resourceReferences()));
        assignment.setMaxAttempts(request.maxAttempts() == null ? 1 : request.maxAttempts());
        assignmentRepository.save(assignment);

        if (assignment.getStatus() == Assignment.Status.PUBLISHED
                && !Objects.equals(previousDue, assignment.getDueAt())) {
            notifyEnrolledStudents(assignment,
                    "Deadline updated: " + assignment.getTitle()
                            + (assignment.getDueAt() == null ? " (no deadline)" : " (" + assignment.getDueAt() + ")"),
                    "The deadline for \"" + assignment.getTitle() + "\" changed.",
                    "/courses/" + course.getSlug() + "/assignments");
        }
        return trainerView(assignment);
    }

    @Transactional
    public TrainerAssignmentResponse setPublished(String slug, Long assignmentId, boolean published,
                                                  String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assignment assignment = assignmentOf(course, assignmentId);
        if (assignment.getStatus() == Assignment.Status.ARCHIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived assignments cannot be published");
        }
        boolean wasPublished = assignment.getStatus() == Assignment.Status.PUBLISHED;
        assignment.setStatus(published ? Assignment.Status.PUBLISHED : Assignment.Status.DRAFT);
        assignmentRepository.save(assignment);
        if (published && !wasPublished) {
            notifyEnrolledStudents(assignment, "New assignment: " + assignment.getTitle(),
                    "A new assignment is available in your course.",
                    "/courses/" + course.getSlug() + "/assignments");
        }
        return trainerView(assignment);
    }

    /** Archive instead of deleting: submissions and grading history are preserved. */
    @Transactional
    public TrainerAssignmentResponse archiveAssignment(String slug, Long assignmentId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assignment assignment = assignmentOf(course, assignmentId);
        assignment.setStatus(Assignment.Status.ARCHIVED);
        assignmentRepository.save(assignment);
        return trainerView(assignment);
    }

    @Transactional(readOnly = true)
    public List<AssignmentSubmissionResponse> listSubmissions(String slug, Long assignmentId, String actor,
                                                              String status, Boolean late, String search,
                                                              String sort) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        Assignment assignment = assignmentOf(course, assignmentId);
        String statusFilter = status == null || status.isBlank() ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ALL", "SUBMITTED", "UNDER_REVIEW", "GRADED", "RESUBMISSION_REQUESTED").contains(statusFilter)) {
            throw new IllegalArgumentException("Invalid submission status filter");
        }
        String sortKey = sort == null || sort.isBlank() ? "submitted_desc" : sort.trim().toLowerCase(Locale.ROOT);
        Comparator<AssignmentSubmission> comparator = switch (sortKey) {
            case "submitted_asc" -> Comparator.comparing(AssignmentSubmission::getSubmittedAt);
            case "marks_desc" -> Comparator.comparing(AssignmentSubmission::getMarksAwarded,
                    Comparator.nullsLast(Comparator.reverseOrder()));
            case "marks_asc" -> Comparator.comparing(AssignmentSubmission::getMarksAwarded,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "submitted_desc" -> Comparator.comparing(AssignmentSubmission::getSubmittedAt).reversed();
            default -> throw new IllegalArgumentException("Invalid sort option");
        };
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        return submissionRepository.findByAssignmentOrderBySubmittedAtDesc(assignment).stream()
                .filter(submission -> "ALL".equals(statusFilter)
                        || statusFilter.equals(submission.getStatus().name()))
                .filter(submission -> late == null || Objects.equals(late, submission.getLate()))
                .filter(submission -> term.isEmpty()
                        || submission.getStudent().getUsername().toLowerCase(Locale.ROOT).contains(term)
                        || submission.getStudent().getEmail().toLowerCase(Locale.ROOT).contains(term))
                .sorted(comparator)
                .map(submission -> submissionView(submission, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public AssignmentSubmissionResponse getSubmission(String slug, Long assignmentId, Long submissionId,
                                                      String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        Assignment assignment = assignmentOf(course, assignmentId);
        return submissionView(submissionOf(assignment, submissionId), true);
    }

    @Transactional
    public AssignmentSubmissionResponse gradeSubmission(String slug, Long assignmentId, Long submissionId,
                                                        GradeSubmissionRequest request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assignment assignment = assignmentOf(course, assignmentId);
        AssignmentSubmission submission = submissionOf(assignment, submissionId);
        User trainer = user(actor);

        boolean requestResubmission = Boolean.TRUE.equals(request.requestResubmission());
        Integer marks = request.marksAwarded();
        if (marks != null) {
            if (marks < 0) throw new IllegalArgumentException("Marks cannot be negative");
            if (marks > assignment.getMaxMarks()) {
                throw new IllegalArgumentException("Marks cannot exceed the maximum marks (" + assignment.getMaxMarks() + ")");
            }
        }
        if (!requestResubmission && marks == null) {
            throw new IllegalArgumentException("Marks are required to grade a submission");
        }
        if (requestResubmission && (request.feedback() == null || request.feedback().isBlank())) {
            throw new IllegalArgumentException("Feedback is required when requesting a resubmission");
        }

        submission.setMarksAwarded(marks);
        submission.setFeedback(trimToNull(request.feedback()));
        submission.setStatus(requestResubmission
                ? AssignmentSubmission.Status.RESUBMISSION_REQUESTED : AssignmentSubmission.Status.GRADED);
        submission.setGradedBy(trainer);
        submission.setGradedAt(LocalDateTime.now());
        submissionRepository.save(submission);
        gradeRepository.save(AssignmentGradeRecord.builder()
                .submission(submission)
                .marksAwarded(marks)
                .feedback(submission.getFeedback())
                .status(submission.getStatus().name())
                .gradedBy(trainer)
                .gradedAt(submission.getGradedAt())
                .build());

        notificationService.notify(submission.getStudent(), "GRADE",
                (requestResubmission ? "Resubmission requested: " : "Assignment graded: ") + assignment.getTitle(),
                submission.getFeedback() == null ? "Your assignment was reviewed." : submission.getFeedback(),
                "/courses/" + course.getSlug() + "/assignments");
        return submissionView(submission, true);
    }

    // ------------------------------------------------------------- student

    @Transactional(readOnly = true)
    public List<StudentAssignmentResponse> listStudentAssignments(String slug, String username) {
        StudentContext context = studentContext(slug, username);
        return assignmentRepository
                .findByCourseAndStatusOrderByDueAtAsc(context.course(), Assignment.Status.PUBLISHED)
                .stream().map(assignment -> studentView(assignment, context.student())).toList();
    }

    @Transactional(readOnly = true)
    public StudentAssignmentResponse getStudentAssignment(String slug, Long assignmentId, String username) {
        StudentContext context = studentContext(slug, username);
        return studentView(publishedAssignmentOf(context.course(), assignmentId), context.student());
    }

    @Transactional
    public AssignmentSubmissionResponse submit(String slug, Long assignmentId,
                                               AssignmentSubmissionRequest request, String username) {
        StudentContext context = studentContext(slug, username);
        Assignment assignment = publishedAssignmentOf(context.course(), assignmentId);
        LocalDateTime now = LocalDateTime.now();

        if (assignment.getStartAt() != null && now.isBefore(assignment.getStartAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This assignment is not open yet");
        }
        boolean late = assignment.getDueAt() != null && now.isAfter(assignment.getDueAt());
        if (late && !Boolean.TRUE.equals(assignment.getLateSubmissionAllowed())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The deadline has passed for this assignment");
        }
        long attempts = submissionRepository.countByAssignmentAndStudent(assignment, context.student());
        int maxAttempts = assignment.getMaxAttempts() == null ? 1 : assignment.getMaxAttempts();
        if (attempts >= maxAttempts) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Maximum number of attempts reached");
        }

        String type = request.submissionType().trim().toUpperCase(Locale.ROOT);
        if (!parseTypes(assignment.getAllowedSubmissionTypes()).contains(type)) {
            throw new IllegalArgumentException("Submission type " + type + " is not allowed for this assignment");
        }
        String content = trimToNull(request.content());
        String code = trimToNull(request.codeContent());
        String url = trimToNull(request.externalUrl());
        if ("TEXT".equals(type) && content == null) {
            throw new IllegalArgumentException("Text content is required for a TEXT submission");
        }
        if ("CODE".equals(type) && code == null) {
            throw new IllegalArgumentException("Code is required for a CODE submission");
        }
        if ("LINK".equals(type)) {
            if (url == null) {
                throw new IllegalArgumentException("A valid http(s) link is required for a LINK submission");
            }
            url = VideoUrlValidator.validateOptionalHttpUrl(url, "External link");
        }

        AssignmentSubmission submission = submissionRepository.save(AssignmentSubmission.builder()
                .assignment(assignment)
                .student(context.student())
                .attemptNumber((int) attempts + 1)
                .submissionType(type)
                .content(content)
                .codeContent(code)
                .externalUrl(url)
                .late(late)
                .status(AssignmentSubmission.Status.SUBMITTED)
                .build());

        if (assignment.getCreatedBy() != null) {
            notificationService.notify(assignment.getCreatedBy(), "ASSIGNMENT",
                    "New submission: " + assignment.getTitle(),
                    context.student().getUsername() + " submitted an assignment.",
                    "/trainer/courses/" + context.course().getSlug() + "/assignments/"
                            + assignment.getId() + "/submissions");
        }
        return submissionView(submission, false);
    }

    @Transactional(readOnly = true)
    public List<AssignmentSubmissionResponse> mySubmissions(String slug, Long assignmentId, String username) {
        StudentContext context = studentContext(slug, username);
        Assignment assignment = publishedAssignmentOf(context.course(), assignmentId);
        return submissionRepository
                .findByAssignmentAndStudentOrderByAttemptNumberDesc(assignment, context.student())
                .stream().map(submission -> submissionView(submission, false)).toList();
    }

    // ------------------------------------------------------------- helpers

    private record StudentContext(User student, Course course) {
    }

    private StudentContext studentContext(String slug, String username) {
        User student = user(username);
        Course course = courseRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        if (progressRepository.findByUserAndCourse(student, course).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not enrolled in this course");
        }
        return new StudentContext(student, course);
    }

    private Assignment assignmentOf(Course course, Long assignmentId) {
        return assignmentRepository.findByIdAndCourse(assignmentId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Assignment not found in this course"));
    }

    private Assignment publishedAssignmentOf(Course course, Long assignmentId) {
        return assignmentRepository.findByIdAndCourse(assignmentId, course)
                .filter(assignment -> assignment.getStatus() == Assignment.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
    }

    private AssignmentSubmission submissionOf(Assignment assignment, Long submissionId) {
        return submissionRepository.findByIdAndAssignment(submissionId, assignment)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Submission not found for this assignment"));
    }

    private CourseLesson lessonOf(Course course, Long lessonId) {
        if (lessonId == null) return null;
        return lessonRepository.findByIdAndCourse(lessonId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Lesson not found in this course"));
    }

    private User user(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"));
    }

    private void validate(AssignmentRequest request) {
        if (request.passingMarks() > request.maxMarks()) {
            throw new IllegalArgumentException("Passing marks cannot exceed the maximum marks");
        }
        if (request.startAt() != null && request.dueAt() != null
                && !request.dueAt().isAfter(request.startAt())) {
            throw new IllegalArgumentException("The due date must be after the start date");
        }
        normalizeTypes(request.allowedSubmissionTypes());
    }

    private String normalizeTypes(String raw) {
        Set<String> types = parseTypes(raw);
        if (types.isEmpty()) {
            types = Set.of("TEXT", "CODE", "LINK");
        }
        for (String type : types) {
            if (!SUBMISSION_TYPES.contains(type)) {
                throw new IllegalArgumentException("Submission types must be TEXT, CODE or LINK");
            }
        }
        return String.join(",", types);
    }

    private Set<String> parseTypes(String raw) {
        Set<String> types = new LinkedHashSet<>();
        if (raw == null || raw.isBlank()) return types;
        for (String value : raw.split(",")) {
            String type = value.trim().toUpperCase(Locale.ROOT);
            if (!type.isEmpty()) types.add(type);
        }
        return types;
    }

    private void notifyEnrolledStudents(Assignment assignment, String title, String body, String link) {
        progressRepository.findByCourse(assignment.getCourse()).stream()
                .map(progress -> progress.getUser())
                .distinct()
                .forEach(student -> notificationService.notify(student, "ASSIGNMENT", title, body, link));
    }

    private TrainerAssignmentResponse trainerView(Assignment assignment) {
        long total = submissionRepository.countByAssignment(assignment);
        long graded = submissionRepository.countByAssignmentAndStatus(assignment, AssignmentSubmission.Status.GRADED);
        return new TrainerAssignmentResponse(assignment.getId(), assignment.getCourse().getSlug(),
                assignment.getTitle(), assignment.getDescription(), assignment.getInstructions(),
                assignment.getLesson() == null ? null : assignment.getLesson().getId(),
                assignment.getLesson() == null ? null : assignment.getLesson().getTitle(),
                assignment.getMaxMarks(), assignment.getPassingMarks(), assignment.getStartAt(),
                assignment.getDueAt(), assignment.getLateSubmissionAllowed(),
                assignment.getAllowedSubmissionTypes(), assignment.getResourceReferences(),
                assignment.getStatus().name(), assignment.getMaxAttempts(), assignment.getCreatedAt(),
                assignment.getUpdatedAt(), total, graded, total - graded);
    }

    private StudentAssignmentResponse studentView(Assignment assignment, User student) {
        long attempts = submissionRepository.countByAssignmentAndStudent(assignment, student);
        AssignmentSubmissionResponse latest = submissionRepository
                .findFirstByAssignmentAndStudentOrderByAttemptNumberDesc(assignment, student)
                .map(submission -> submissionView(submission, false)).orElse(null);
        String deadlineState = deadlineState(assignment);
        int maxAttempts = assignment.getMaxAttempts() == null ? 1 : assignment.getMaxAttempts();
        boolean canSubmit = attempts < maxAttempts
                && !"CLOSED".equals(deadlineState) && !"UPCOMING".equals(deadlineState);
        return new StudentAssignmentResponse(assignment.getId(), assignment.getTitle(),
                assignment.getDescription(), assignment.getInstructions(), assignment.getMaxMarks(),
                assignment.getPassingMarks(), assignment.getStartAt(), assignment.getDueAt(),
                assignment.getLateSubmissionAllowed(), assignment.getAllowedSubmissionTypes(),
                assignment.getResourceReferences(), assignment.getStatus().name(), maxAttempts, attempts,
                canSubmit, deadlineState, latest);
    }

    private String deadlineState(Assignment assignment) {
        LocalDateTime now = LocalDateTime.now();
        if (assignment.getStartAt() != null && now.isBefore(assignment.getStartAt())) return "UPCOMING";
        if (assignment.getDueAt() == null) return "OPEN";
        if (!now.isAfter(assignment.getDueAt())) return "OPEN";
        return Boolean.TRUE.equals(assignment.getLateSubmissionAllowed()) ? "LATE_ALLOWED" : "CLOSED";
    }

    private AssignmentSubmissionResponse submissionView(AssignmentSubmission submission, boolean withHistory) {
        List<AssignmentSubmissionResponse.GradeRecordView> history = withHistory
                ? gradeRepository.findBySubmissionOrderByGradedAtDesc(submission).stream()
                        .map(record -> new AssignmentSubmissionResponse.GradeRecordView(
                                record.getMarksAwarded(), record.getFeedback(), record.getStatus(),
                                record.getGradedBy() == null ? null : record.getGradedBy().getUsername(),
                                record.getGradedAt()))
                        .collect(Collectors.toList())
                : List.of();
        return new AssignmentSubmissionResponse(submission.getId(),
                submission.getAssignment().getId(), submission.getAssignment().getTitle(),
                submission.getStudent().getId(), submission.getStudent().getUsername(),
                submission.getAttemptNumber(), submission.getSubmissionType(), submission.getContent(),
                submission.getCodeContent(), submission.getExternalUrl(), submission.getSubmittedAt(),
                submission.getLate(), submission.getStatus().name(), submission.getMarksAwarded(),
                submission.getAssignment().getMaxMarks(), submission.getFeedback(),
                submission.getGradedBy() == null ? null : submission.getGradedBy().getUsername(),
                submission.getGradedAt(), history);
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
