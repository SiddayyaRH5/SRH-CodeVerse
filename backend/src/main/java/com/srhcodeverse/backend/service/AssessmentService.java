package com.srhcodeverse.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.dto.AssessmentDtos;
import com.srhcodeverse.backend.dto.AssessmentRequests;
import com.srhcodeverse.backend.entity.Assessment;
import com.srhcodeverse.backend.entity.AssessmentAnswer;
import com.srhcodeverse.backend.entity.AssessmentAttempt;
import com.srhcodeverse.backend.entity.AssessmentQuestion;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.QuestionBankItem;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.AssessmentAnswerRepository;
import com.srhcodeverse.backend.repository.AssessmentAttemptRepository;
import com.srhcodeverse.backend.repository.AssessmentQuestionRepository;
import com.srhcodeverse.backend.repository.AssessmentRepository;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.CourseRepository;
import com.srhcodeverse.backend.repository.QuestionBankItemRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Assessment/quiz engine: trainer authoring, question bank, student attempts,
 * server-enforced deadlines, auto-grading and manual review.
 *
 * Deadlines and scores are always computed on the server; the browser timer is
 * only a display. Attempt and answer history is never deleted.
 */
@Service
public class AssessmentService {

    private final CourseManagementService courseManagement;
    private final CourseRepository courseRepository;
    private final CourseProgressRepository progressRepository;
    private final CourseLessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final AssessmentRepository assessmentRepository;
    private final AssessmentQuestionRepository questionRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final AssessmentAnswerRepository answerRepository;
    private final QuestionBankItemRepository bankRepository;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public AssessmentService(CourseManagementService courseManagement, CourseRepository courseRepository,
                             CourseProgressRepository progressRepository, CourseLessonRepository lessonRepository,
                             UserRepository userRepository, AssessmentRepository assessmentRepository,
                             AssessmentQuestionRepository questionRepository,
                             AssessmentAttemptRepository attemptRepository,
                             AssessmentAnswerRepository answerRepository,
                             QuestionBankItemRepository bankRepository,
                             NotificationService notificationService, ObjectMapper objectMapper) {
        this.courseManagement = courseManagement;
        this.courseRepository = courseRepository;
        this.progressRepository = progressRepository;
        this.lessonRepository = lessonRepository;
        this.userRepository = userRepository;
        this.assessmentRepository = assessmentRepository;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.bankRepository = bankRepository;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    // ================================================================ TRAINER

    @Transactional(readOnly = true)
    public List<AssessmentDtos.TrainerAssessment> listAssessments(String slug, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        return assessmentRepository.findByCourseOrderByCreatedAtDesc(course).stream()
                .map(this::trainerView).toList();
    }

    @Transactional(readOnly = true)
    public AssessmentDtos.TrainerAssessment getAssessment(String slug, Long assessmentId, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        return trainerView(assessmentOf(course, assessmentId));
    }

    @Transactional
    public AssessmentDtos.TrainerAssessment createAssessment(String slug,
                                                             AssessmentRequests.AssessmentConfig request,
                                                             String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        validateWindow(request.availableFrom(), request.availableUntil());
        Assessment assessment = Assessment.builder()
                .course(course)
                .lesson(lessonOf(course, request.lessonId()))
                .title(request.title().trim())
                .description(request.description().trim())
                .instructions(trimToNull(request.instructions()))
                .durationMinutes(request.durationMinutes())
                .passingMarks(request.passingMarks())
                .maxAttempts(request.maxAttempts() == null ? 1 : request.maxAttempts())
                .availableFrom(request.availableFrom())
                .availableUntil(request.availableUntil())
                .resultVisibility(parseVisibility(request.resultVisibility()))
                .randomizeQuestions(Boolean.TRUE.equals(request.randomizeQuestions()))
                .createdBy(user(actor))
                .status(Assessment.Status.DRAFT)
                .build();
        return trainerView(assessmentRepository.save(assessment));
    }

    @Transactional
    public AssessmentDtos.TrainerAssessment updateAssessment(String slug, Long assessmentId,
                                                             AssessmentRequests.AssessmentConfig request,
                                                             String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        if (assessment.getStatus() == Assessment.Status.ARCHIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived assessments cannot be edited");
        }
        validateWindow(request.availableFrom(), request.availableUntil());
        boolean hasAttempts = attemptRepository.countByAssessment(assessment) > 0;
        boolean criticalChange =
                !Objects.equals(assessment.getDurationMinutes(), request.durationMinutes())
                        || !Objects.equals(assessment.getPassingMarks(), request.passingMarks())
                        || !Objects.equals(assessment.getMaxAttempts(), request.maxAttempts() == null ? 1 : request.maxAttempts())
                        || !Objects.equals(assessment.getAvailableFrom(), request.availableFrom())
                        || !Objects.equals(assessment.getAvailableUntil(), request.availableUntil())
                        || assessment.getResultVisibility() != parseVisibility(request.resultVisibility())
                        || !Objects.equals(assessment.getRandomizeQuestions(), Boolean.TRUE.equals(request.randomizeQuestions()));
        if (hasAttempts && criticalChange) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This assessment already has attempts. Critical configuration cannot change.");
        }
        assessment.setTitle(request.title().trim());
        assessment.setDescription(request.description().trim());
        assessment.setInstructions(trimToNull(request.instructions()));
        assessment.setLesson(lessonOf(course, request.lessonId()));
        assessment.setDurationMinutes(request.durationMinutes());
        assessment.setPassingMarks(request.passingMarks());
        assessment.setMaxAttempts(request.maxAttempts() == null ? 1 : request.maxAttempts());
        assessment.setAvailableFrom(request.availableFrom());
        assessment.setAvailableUntil(request.availableUntil());
        assessment.setResultVisibility(parseVisibility(request.resultVisibility()));
        assessment.setRandomizeQuestions(Boolean.TRUE.equals(request.randomizeQuestions()));
        return trainerView(assessmentRepository.save(assessment));
    }

    @Transactional
    public AssessmentDtos.TrainerAssessment setPublished(String slug, Long assessmentId, boolean published,
                                                         String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        if (assessment.getStatus() == Assessment.Status.ARCHIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived assessments cannot be published");
        }
        if (published) {
            List<AssessmentQuestion> questions = questionsOf(assessment);
            if (questions.isEmpty()) {
                throw new IllegalArgumentException("Add at least one question before publishing");
            }
            if (assessment.getPassingMarks() > totalMarks(questions)) {
                throw new IllegalArgumentException("Passing marks cannot exceed the total marks");
            }
        }
        boolean wasPublished = assessment.getStatus() == Assessment.Status.PUBLISHED;
        assessment.setStatus(published ? Assessment.Status.PUBLISHED : Assessment.Status.DRAFT);
        assessmentRepository.save(assessment);
        if (published && !wasPublished) {
            progressRepository.findByCourse(course).stream().map(p -> p.getUser()).distinct()
                    .forEach(student -> notificationService.notify(student, "ASSIGNMENT",
                            "New assessment: " + assessment.getTitle(),
                            "A new assessment is available in your course.",
                            "/courses/" + course.getSlug() + "/assessments"));
        }
        return trainerView(assessment);
    }

    @Transactional
    public AssessmentDtos.TrainerAssessment archiveAssessment(String slug, Long assessmentId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        assessment.setStatus(Assessment.Status.ARCHIVED);
        return trainerView(assessmentRepository.save(assessment));
    }

    @Transactional
    public AssessmentDtos.TrainerAssessment setResultsReleased(String slug, Long assessmentId,
                                                                boolean released, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        assessment.setResultsReleased(released);
        return trainerView(assessmentRepository.save(assessment));
    }

    // ------------------------------------------------------------ questions

    @Transactional(readOnly = true)
    public List<AssessmentDtos.TrainerQuestion> listQuestions(String slug, Long assessmentId, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        return questionsOf(assessment).stream().map(this::trainerQuestionView).toList();
    }

    @Transactional
    public AssessmentDtos.TrainerQuestion addQuestion(String slug, Long assessmentId,
                                                       AssessmentRequests.Question request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        requireNoAttempts(assessment);
        ValidatedQuestion validated = validateQuestion(request.type(), request.prompt(), request.options(),
                request.correctAnswer(), request.marks(), request.negativeMarks());
        AssessmentQuestion question = questionRepository.save(AssessmentQuestion.builder()
                .assessment(assessment)
                .type(validated.type())
                .prompt(request.prompt().trim())
                .optionsJson(toJson(validated.options()))
                .correctAnswerJson(toJson(validated.correctAnswer()))
                .explanation(trimToNull(request.explanation()))
                .marks(request.marks())
                .negativeMarks(request.negativeMarks() == null ? 0 : request.negativeMarks())
                .difficulty(trimToNull(request.difficulty()))
                .tags(trimToNull(request.tags()))
                .displayOrder((int) questionRepository.countByAssessment(assessment))
                .build());
        return trainerQuestionView(question);
    }

    @Transactional
    public AssessmentDtos.TrainerQuestion updateQuestion(String slug, Long assessmentId, Long questionId,
                                                          AssessmentRequests.Question request, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        requireNoAttempts(assessment);
        AssessmentQuestion question = questionOf(assessment, questionId);
        ValidatedQuestion validated = validateQuestion(request.type(), request.prompt(), request.options(),
                request.correctAnswer(), request.marks(), request.negativeMarks());
        question.setType(validated.type());
        question.setPrompt(request.prompt().trim());
        question.setOptionsJson(toJson(validated.options()));
        question.setCorrectAnswerJson(toJson(validated.correctAnswer()));
        question.setExplanation(trimToNull(request.explanation()));
        question.setMarks(request.marks());
        question.setNegativeMarks(request.negativeMarks() == null ? 0 : request.negativeMarks());
        question.setDifficulty(trimToNull(request.difficulty()));
        question.setTags(trimToNull(request.tags()));
        return trainerQuestionView(questionRepository.save(question));
    }

    @Transactional
    public void deleteQuestion(String slug, Long assessmentId, Long questionId, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        requireNoAttempts(assessment);
        AssessmentQuestion question = questionOf(assessment, questionId);
        questionRepository.delete(question);
        questionRepository.flush();
        List<AssessmentQuestion> remaining = questionsOf(assessment);
        for (int index = 0; index < remaining.size(); index++) {
            remaining.get(index).setDisplayOrder(index);
        }
        questionRepository.flush();
    }

    @Transactional
    public List<AssessmentDtos.TrainerQuestion> reorderQuestions(String slug, Long assessmentId,
                                                                 List<Long> questionIds, String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        requireNoAttempts(assessment);
        List<AssessmentQuestion> questions = questionsOf(assessment);
        Set<Long> existing = questions.stream().map(AssessmentQuestion::getId).collect(Collectors.toSet());
        if (questionIds.size() != existing.size() || new HashSet<>(questionIds).size() != questionIds.size()
                || !new HashSet<>(questionIds).equals(existing)) {
            throw new IllegalArgumentException("questionIds must contain every question exactly once");
        }
        Map<Long, AssessmentQuestion> byId = questions.stream()
                .collect(Collectors.toMap(AssessmentQuestion::getId, Function.identity()));
        for (int index = 0; index < questionIds.size(); index++) {
            byId.get(questionIds.get(index)).setDisplayOrder(index);
        }
        questionRepository.flush();
        return questionsOf(assessment).stream().map(this::trainerQuestionView).toList();
    }

    @Transactional
    public AssessmentDtos.TrainerQuestion addQuestionFromBank(String slug, Long assessmentId, Long bankItemId,
                                                               String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        requireNoAttempts(assessment);
        QuestionBankItem item = bankRepository.findByIdAndOwner(bankItemId, user(actor))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bank question not found"));
        AssessmentQuestion question = questionRepository.save(AssessmentQuestion.builder()
                .assessment(assessment)
                .type(item.getType())
                .prompt(item.getPrompt())
                .optionsJson(item.getOptionsJson())
                .correctAnswerJson(item.getCorrectAnswerJson())
                .explanation(item.getExplanation())
                .marks(item.getMarks())
                .negativeMarks(item.getNegativeMarks())
                .difficulty(item.getDifficulty())
                .tags(item.getTags())
                .displayOrder((int) questionRepository.countByAssessment(assessment))
                .build());
        return trainerQuestionView(question);
    }

    // --------------------------------------------------------------- results

    @Transactional(readOnly = true)
    public Map<String, Object> getResults(String slug, Long assessmentId, String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        List<AssessmentAttempt> attempts = attemptRepository.findByAssessmentOrderByStartedAtDesc(assessment);
        List<AssessmentAttempt> submitted = attempts.stream()
                .filter(attempt -> attempt.getStatus() != AssessmentAttempt.Status.IN_PROGRESS).toList();
        List<Integer> scores = submitted.stream().map(AssessmentAttempt::getScore)
                .filter(Objects::nonNull).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("assessmentId", assessment.getId());
        out.put("title", assessment.getTitle());
        out.put("totalAttempts", attempts.size());
        out.put("submittedAttempts", submitted.size());
        out.put("averageScore", scores.isEmpty() ? 0
                : Math.round(scores.stream().mapToInt(Integer::intValue).average().orElse(0) * 10) / 10.0);
        out.put("passPercentage", submitted.isEmpty() ? 0
                : Math.round(submitted.stream().filter(a -> Boolean.TRUE.equals(a.getPassed())).count()
                        * 100.0 / submitted.size()));
        out.put("highestScore", scores.stream().max(Integer::compareTo).orElse(0));
        out.put("lowestScore", scores.stream().min(Integer::compareTo).orElse(0));

        List<Map<String, Object>> questionStats = new ArrayList<>();
        for (AssessmentQuestion question : questionsOf(assessment)) {
            long answered = 0;
            long correct = 0;
            int earned = 0;
            for (AssessmentAttempt attempt : submitted) {
                AssessmentAnswer answer = answerRepository.findByAttemptAndQuestion(attempt, question).orElse(null);
                if (answer == null) continue;
                answered++;
                if (Boolean.TRUE.equals(answer.getCorrect())) correct++;
                if (answer.getMarksAwarded() != null) earned += answer.getMarksAwarded();
            }
            Map<String, Object> stat = new LinkedHashMap<>();
            stat.put("questionId", question.getId());
            stat.put("prompt", question.getPrompt());
            stat.put("type", question.getType().name());
            stat.put("marks", question.getMarks());
            stat.put("answered", answered);
            stat.put("correct", correct);
            stat.put("averageMarks", answered == 0 ? 0 : Math.round(earned * 10.0 / answered) / 10.0);
            questionStats.add(stat);
        }
        out.put("questionStats", questionStats);
        return out;
    }

    @Transactional(readOnly = true)
    public List<AssessmentDtos.AttemptResult> listAttemptsForGrading(String slug, Long assessmentId,
                                                                      String actor) {
        Course course = courseManagement.requireManageableCourse(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        return attemptRepository.findByAssessmentOrderByStartedAtDesc(assessment).stream()
                .filter(attempt -> attempt.getStatus() != AssessmentAttempt.Status.IN_PROGRESS)
                .map(attempt -> resultView(attempt, true)).toList();
    }

    @Transactional
    public AssessmentDtos.AttemptResult gradeAnswer(String slug, Long assessmentId, Long attemptId,
                                                    Long questionId, AssessmentRequests.Grade request,
                                                    String actor) {
        Course course = courseManagement.requireManageableCourseForUpdate(slug, actor);
        Assessment assessment = assessmentOf(course, assessmentId);
        AssessmentAttempt attempt = attemptRepository.findByIdAndAssessment(attemptId, assessment)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));
        if (attempt.getStatus() == AssessmentAttempt.Status.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The attempt is still in progress");
        }
        AssessmentQuestion question = questionOf(assessment, questionId);
        AssessmentAnswer answer = answerRepository.findByAttemptAndQuestion(attempt, question)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Answer not found"));
        Integer marks = request.marksAwarded();
        if (marks != null && marks > question.getMarks()) {
            throw new IllegalArgumentException("Marks cannot exceed the question marks (" + question.getMarks() + ")");
        }
        User trainer = user(actor);
        answer.setMarksAwarded(marks);
        answer.setFeedback(trimToNull(request.feedback()));
        answer.setGradedBy(trainer);
        answer.setGradedAt(LocalDateTime.now());
        answer.setCorrect(marks != null && marks >= question.getMarks());
        answerRepository.save(answer);

        recomputeAttempt(attempt);
        boolean allGraded = answerRepository.findByAttempt(attempt).stream()
                .allMatch(saved -> saved.getMarksAwarded() != null || saved.getCorrect() == null
                        && saved.getAnswerText() == null);
        if (allGraded) {
            attempt.setGradingStatus("MANUALLY_GRADED");
            attempt.setStatus(AssessmentAttempt.Status.GRADED);
        }
        attemptRepository.save(attempt);
        notificationService.notify(attempt.getStudent(), "GRADE",
                "Assessment feedback: " + assessment.getTitle(),
                request.feedback() == null ? "Your assessment was reviewed." : request.feedback(),
                "/courses/" + course.getSlug() + "/assessments");
        return resultView(attempt, true);
    }

    // ================================================================= BANK

    @Transactional(readOnly = true)
    public List<AssessmentDtos.BankItem> listBank(String actor) {
        return bankRepository.findByOwnerOrderByCreatedAtDesc(user(actor)).stream()
                .map(this::bankItemView).toList();
    }

    @Transactional
    public AssessmentDtos.BankItem createBankItem(AssessmentRequests.BankItem request, String actor) {
        ValidatedQuestion validated = validateQuestion(request.type(), request.prompt(), request.options(),
                request.correctAnswer(), request.marks(), request.negativeMarks());
        QuestionBankItem item = bankRepository.save(QuestionBankItem.builder()
                .owner(user(actor))
                .type(validated.type())
                .prompt(request.prompt().trim())
                .optionsJson(toJson(validated.options()))
                .correctAnswerJson(toJson(validated.correctAnswer()))
                .explanation(trimToNull(request.explanation()))
                .marks(request.marks())
                .negativeMarks(request.negativeMarks() == null ? 0 : request.negativeMarks())
                .difficulty(trimToNull(request.difficulty()))
                .tags(trimToNull(request.tags()))
                .build());
        return bankItemView(item);
    }

    @Transactional
    public void deleteBankItem(Long bankItemId, String actor) {
        QuestionBankItem item = bankRepository.findByIdAndOwner(bankItemId, user(actor))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bank question not found"));
        bankRepository.delete(item);
    }

    // =============================================================== STUDENT

    @Transactional(readOnly = true)
    public List<AssessmentDtos.StudentAssessment> listStudentAssessments(String slug, String username) {
        StudentContext context = studentContext(slug, username);
        return assessmentRepository.findByCourseOrderByCreatedAtDesc(context.course()).stream()
                .filter(assessment -> assessment.getStatus() == Assessment.Status.PUBLISHED)
                .map(assessment -> studentAssessmentView(assessment, context.student())).toList();
    }

    @Transactional(readOnly = true)
    public AssessmentDtos.StudentAssessment getStudentAssessment(String slug, Long assessmentId, String username) {
        StudentContext context = studentContext(slug, username);
        return studentAssessmentView(publishedAssessmentOf(context.course(), assessmentId), context.student());
    }

    @Transactional
    public AssessmentDtos.Attempt startAttempt(String slug, Long assessmentId, String username) {
        StudentContext context = studentContext(slug, username);
        Assessment assessment = publishedAssessmentOf(context.course(), assessmentId);
        LocalDateTime now = LocalDateTime.now();
        if (assessment.getAvailableFrom() != null && now.isBefore(assessment.getAvailableFrom())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This assessment is not open yet");
        }
        if (assessment.getAvailableUntil() != null && now.isAfter(assessment.getAvailableUntil())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This assessment is closed");
        }
        // Resume an existing in-progress attempt instead of creating a second one.
        AssessmentAttempt inProgress = attemptRepository
                .findFirstByAssessmentAndStudentAndStatusOrderByAttemptNumberDesc(
                        assessment, context.student(), AssessmentAttempt.Status.IN_PROGRESS)
                .orElse(null);
        if (inProgress != null) {
            expireIfNeeded(inProgress);
            if (inProgress.getStatus() == AssessmentAttempt.Status.IN_PROGRESS) {
                return attemptView(inProgress);
            }
        }
        long used = attemptRepository.countByAssessmentAndStudent(assessment, context.student());
        int max = assessment.getMaxAttempts() == null ? 1 : assessment.getMaxAttempts();
        if (used >= max) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Maximum number of attempts reached");
        }

        List<AssessmentQuestion> questions = questionsOf(assessment);
        List<Long> order = questions.stream().map(AssessmentQuestion::getId).collect(Collectors.toCollection(ArrayList::new));
        if (Boolean.TRUE.equals(assessment.getRandomizeQuestions())) {
            Collections.shuffle(order);
        }
        LocalDateTime deadline = now.plusMinutes(assessment.getDurationMinutes());
        if (assessment.getAvailableUntil() != null && deadline.isAfter(assessment.getAvailableUntil())) {
            deadline = assessment.getAvailableUntil();
        }
        AssessmentAttempt attempt = attemptRepository.save(AssessmentAttempt.builder()
                .assessment(assessment)
                .student(context.student())
                .attemptNumber((int) used + 1)
                .status(AssessmentAttempt.Status.IN_PROGRESS)
                .startedAt(now)
                .deadlineAt(deadline)
                .questionOrder(order.stream().map(String::valueOf).collect(Collectors.joining(",")))
                .build());
        return attemptView(attempt);
    }

    @Transactional
    public AssessmentDtos.Attempt getAttempt(String slug, Long assessmentId, Long attemptId, String username) {
        StudentContext context = studentContext(slug, username);
        Assessment assessment = publishedAssessmentOf(context.course(), assessmentId);
        AssessmentAttempt attempt = ownAttempt(assessment, context.student(), attemptId);
        expireIfNeeded(attempt);
        return attemptView(attempt);
    }

    @Transactional
    public AssessmentDtos.SavedAnswer saveAnswer(String slug, Long assessmentId, Long attemptId,
                                                 AssessmentRequests.Answer request, String username) {
        StudentContext context = studentContext(slug, username);
        Assessment assessment = publishedAssessmentOf(context.course(), assessmentId);
        AssessmentAttempt attempt = ownAttemptForUpdate(assessment, context.student(), attemptId);
        if (expireIfNeeded(attempt)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The attempt deadline has passed and was submitted");
        }
        if (attempt.getStatus() != AssessmentAttempt.Status.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This attempt is already submitted");
        }
        AssessmentQuestion question = questionOf(assessment, request.questionId());
        AssessmentAnswer answer = answerRepository.findByAttemptAndQuestion(attempt, question)
                .orElseGet(() -> AssessmentAnswer.builder().attempt(attempt).question(question).build());
        answer.setSelectedOptionsJson(toJson(request.selectedOptions() == null ? List.of() : request.selectedOptions()));
        answer.setAnswerText(trimToNull(request.answerText()));
        answer.setMarkedForReview(Boolean.TRUE.equals(request.markedForReview()));
        answerRepository.save(answer);
        return new AssessmentDtos.SavedAnswer(question.getId(),
                fromJsonList(answer.getSelectedOptionsJson()), answer.getAnswerText(),
                answer.getMarkedForReview());
    }

    @Transactional
    public AssessmentDtos.AttemptResult submitAttempt(String slug, Long assessmentId, Long attemptId,
                                                      String username) {
        StudentContext context = studentContext(slug, username);
        Assessment assessment = publishedAssessmentOf(context.course(), assessmentId);
        AssessmentAttempt attempt = ownAttemptForUpdate(assessment, context.student(), attemptId);
        // Idempotent: a repeated submit returns the existing result.
        if (attempt.getStatus() != AssessmentAttempt.Status.IN_PROGRESS) {
            return resultView(attempt, resultsVisible(assessment));
        }
        gradeAttempt(attempt, LocalDateTime.now().isAfter(attempt.getDeadlineAt()));
        return resultView(attempt, resultsVisible(assessment));
    }

    @Transactional(readOnly = true)
    public List<AssessmentDtos.AttemptResult> getStudentResults(String slug, Long assessmentId, String username) {
        StudentContext context = studentContext(slug, username);
        Assessment assessment = publishedAssessmentOf(context.course(), assessmentId);
        boolean visible = resultsVisible(assessment);
        return attemptRepository.findByAssessmentAndStudentOrderByAttemptNumberDesc(assessment, context.student())
                .stream().map(attempt -> resultView(attempt, visible)).toList();
    }

    // ================================================================ HELPERS

    private record StudentContext(User student, Course course) {
    }

    private record ValidatedQuestion(AssessmentQuestion.Type type, List<String> options,
                                     List<String> correctAnswer) {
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

    private User user(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"));
    }

    private Assessment assessmentOf(Course course, Long assessmentId) {
        return assessmentRepository.findByIdAndCourse(assessmentId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Assessment not found in this course"));
    }

    private Assessment publishedAssessmentOf(Course course, Long assessmentId) {
        return assessmentRepository.findByIdAndCourse(assessmentId, course)
                .filter(assessment -> assessment.getStatus() == Assessment.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found"));
    }

    private AssessmentQuestion questionOf(Assessment assessment, Long questionId) {
        return questionRepository.findByIdAndAssessment(questionId, assessment)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Question not found in this assessment"));
    }

    private AssessmentAttempt ownAttempt(Assessment assessment, User student, Long attemptId) {
        return attemptRepository.findByIdAndAssessmentAndStudent(attemptId, assessment, student)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));
    }

    private AssessmentAttempt ownAttemptForUpdate(Assessment assessment, User student, Long attemptId) {
        AssessmentAttempt attempt = attemptRepository.findByIdForUpdate(attemptId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));
        if (!Objects.equals(attempt.getAssessment().getId(), assessment.getId())
                || !Objects.equals(attempt.getStudent().getId(), student.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found");
        }
        return attempt;
    }

    private CourseLesson lessonOf(Course course, Long lessonId) {
        if (lessonId == null) return null;
        return lessonRepository.findByIdAndCourse(lessonId, course)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Lesson not found in this course"));
    }

    private List<AssessmentQuestion> questionsOf(Assessment assessment) {
        return questionRepository.findByAssessmentOrderByDisplayOrderAsc(assessment);
    }

    private int totalMarks(List<AssessmentQuestion> questions) {
        return questions.stream().mapToInt(question -> question.getMarks() == null ? 0 : question.getMarks()).sum();
    }

    private void requireNoAttempts(Assessment assessment) {
        if (attemptRepository.countByAssessment(assessment) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This assessment already has attempts. Questions cannot be changed.");
        }
    }

    private void validateWindow(LocalDateTime from, LocalDateTime until) {
        if (from != null && until != null && !until.isAfter(from)) {
            throw new IllegalArgumentException("The availability end must be after the start");
        }
    }

    private Assessment.ResultVisibility parseVisibility(String value) {
        if (value == null || value.isBlank()) return Assessment.ResultVisibility.AFTER_SUBMISSION;
        try {
            return Assessment.ResultVisibility.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("resultVisibility must be IMMEDIATE, AFTER_SUBMISSION, AFTER_DUE, MANUAL or NEVER");
        }
    }

    private ValidatedQuestion validateQuestion(String type, String prompt, List<String> options,
                                               List<String> correctAnswer, Integer marks, Integer negativeMarks) {
        AssessmentQuestion.Type parsed;
        try {
            parsed = AssessmentQuestion.Type.valueOf(type.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unsupported question type");
        }
        List<String> cleanOptions = options == null ? new ArrayList<>()
                : options.stream().filter(Objects::nonNull).map(String::trim).filter(v -> !v.isEmpty()).toList();
        List<String> cleanAnswers = correctAnswer == null ? new ArrayList<>()
                : correctAnswer.stream().filter(Objects::nonNull).map(String::trim).filter(v -> !v.isEmpty()).toList();
        if (marks == null || marks < 1) {
            throw new IllegalArgumentException("Marks must be positive");
        }
        if (negativeMarks != null && negativeMarks < 0) {
            throw new IllegalArgumentException("Negative marks cannot be negative");
        }
        switch (parsed) {
            case SINGLE_CHOICE, MULTIPLE_SELECT -> {
                if (cleanOptions.size() < 2) {
                    throw new IllegalArgumentException("Choice questions require at least two options");
                }
                if (cleanAnswers.isEmpty() || !cleanOptions.containsAll(cleanAnswers)) {
                    throw new IllegalArgumentException("The answer key must be selected from the options");
                }
                if (parsed == AssessmentQuestion.Type.SINGLE_CHOICE && cleanAnswers.size() != 1) {
                    throw new IllegalArgumentException("Single-choice questions require exactly one correct answer");
                }
                if (parsed == AssessmentQuestion.Type.MULTIPLE_SELECT && cleanAnswers.size() < 1) {
                    throw new IllegalArgumentException("Multiple-select questions require at least one correct answer");
                }
            }
            case TRUE_FALSE -> {
                cleanOptions = List.of("True", "False");
                if (cleanAnswers.size() != 1
                        || !(cleanAnswers.get(0).equalsIgnoreCase("true") || cleanAnswers.get(0).equalsIgnoreCase("false"))) {
                    throw new IllegalArgumentException("True/False questions require True or False as the answer");
                }
                cleanAnswers = List.of(cleanAnswers.get(0).toLowerCase(Locale.ROOT).equals("true") ? "True" : "False");
            }
            case FILL_BLANK -> {
                if (cleanAnswers.isEmpty()) {
                    throw new IllegalArgumentException("Fill-in-the-blank questions require accepted answers");
                }
            }
            case SHORT_ANSWER -> {
                // Manually graded; no answer key required.
            }
        }
        return new ValidatedQuestion(parsed, cleanOptions, cleanAnswers);
    }

    // ------------------------------------------------------- attempt expiry

    /** Returns true when the attempt was auto-submitted because its deadline passed. */
    private boolean expireIfNeeded(AssessmentAttempt attempt) {
        if (attempt.getStatus() == AssessmentAttempt.Status.IN_PROGRESS
                && LocalDateTime.now().isAfter(attempt.getDeadlineAt())) {
            gradeAttempt(attempt, true);
            return true;
        }
        return false;
    }

    private void gradeAttempt(AssessmentAttempt attempt, boolean auto) {
        List<AssessmentQuestion> questions = questionsOf(attempt.getAssessment());
        Map<Long, AssessmentAnswer> answers = answerRepository.findByAttempt(attempt).stream()
                .collect(Collectors.toMap(answer -> answer.getQuestion().getId(), Function.identity()));
        boolean needsManual = false;
        for (AssessmentQuestion question : questions) {
            AssessmentAnswer answer = answers.get(question.getId());
            if (answer == null) {
                continue;
            }
            if (question.getType() == AssessmentQuestion.Type.SHORT_ANSWER) {
                if (answer.getMarksAwarded() == null && answer.getAnswerText() != null
                        && !answer.getAnswerText().isBlank()) {
                    needsManual = true;
                }
            } else if (answer.getMarksAwarded() == null) {
                autoGrade(question, answer);
            }
        }
        attempt.setSubmittedAt(attempt.getSubmittedAt() == null ? LocalDateTime.now() : attempt.getSubmittedAt());
        attempt.setGradingStatus(needsManual ? "PENDING_MANUAL" : "AUTO_GRADED");
        attempt.setStatus(auto ? AssessmentAttempt.Status.AUTO_SUBMITTED
                : needsManual ? AssessmentAttempt.Status.SUBMITTED : AssessmentAttempt.Status.GRADED);
        recomputeAttempt(attempt);
    }

    private void autoGrade(AssessmentQuestion question, AssessmentAnswer answer) {
        List<String> selected = fromJsonList(answer.getSelectedOptionsJson());
        List<String> key = fromJsonList(question.getCorrectAnswerJson());
        boolean correct;
        switch (question.getType()) {
            case SINGLE_CHOICE, TRUE_FALSE -> correct = selected.size() == 1 && key.size() == 1
                    && selected.get(0).equalsIgnoreCase(key.get(0));
            case MULTIPLE_SELECT -> correct = !selected.isEmpty()
                    && new HashSet<>(selected).equals(new HashSet<>(key));
            case FILL_BLANK -> {
                String given = answer.getAnswerText() == null ? "" : normalizeText(answer.getAnswerText());
                correct = !given.isEmpty() && key.stream().map(this::normalizeText).anyMatch(given::equals);
            }
            default -> {
                return;
            }
        }
        answer.setCorrect(correct);
        int marks = question.getMarks() == null ? 0 : question.getMarks();
        int negative = question.getNegativeMarks() == null ? 0 : question.getNegativeMarks();
        answer.setMarksAwarded(correct ? marks : -negative);
        answerRepository.save(answer);
    }

    private void recomputeAttempt(AssessmentAttempt attempt) {
        List<AssessmentQuestion> questions = questionsOf(attempt.getAssessment());
        int total = totalMarks(questions);
        int score = answerRepository.findByAttempt(attempt).stream()
                .map(AssessmentAnswer::getMarksAwarded)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
        int percentage = total == 0 ? 0 : (int) Math.round(score * 100.0 / total);
        percentage = Math.max(0, Math.min(100, percentage));
        attempt.setScore(score);
        attempt.setTotalMarks(total);
        attempt.setPercentage(percentage);
        attempt.setPassed(score >= (attempt.getAssessment().getPassingMarks() == null
                ? 0 : attempt.getAssessment().getPassingMarks()));
        attemptRepository.save(attempt);
    }

    private String normalizeText(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private boolean resultsVisible(Assessment assessment) {
        return switch (assessment.getResultVisibility()) {
            case IMMEDIATE, AFTER_SUBMISSION -> true;
            case AFTER_DUE -> assessment.getAvailableUntil() != null
                    && LocalDateTime.now().isAfter(assessment.getAvailableUntil());
            case MANUAL -> Boolean.TRUE.equals(assessment.getResultsReleased());
            case NEVER -> false;
        };
    }

    // ------------------------------------------------------------- mapping

    private AssessmentDtos.TrainerAssessment trainerView(Assessment assessment) {
        List<AssessmentQuestion> questions = questionsOf(assessment);
        return new AssessmentDtos.TrainerAssessment(assessment.getId(), assessment.getCourse().getSlug(),
                assessment.getTitle(), assessment.getDescription(), assessment.getInstructions(),
                assessment.getLesson() == null ? null : assessment.getLesson().getId(),
                assessment.getDurationMinutes(), assessment.getPassingMarks(), totalMarks(questions),
                assessment.getMaxAttempts(), assessment.getAvailableFrom(), assessment.getAvailableUntil(),
                assessment.getResultVisibility().name(), assessment.getResultsReleased(),
                assessment.getRandomizeQuestions(), assessment.getStatus().name(), questions.size(),
                attemptRepository.countByAssessment(assessment), assessment.getCreatedAt());
    }

    private AssessmentDtos.TrainerQuestion trainerQuestionView(AssessmentQuestion question) {
        return new AssessmentDtos.TrainerQuestion(question.getId(), question.getAssessment().getId(),
                question.getType().name(), question.getPrompt(), fromJsonList(question.getOptionsJson()),
                fromJsonList(question.getCorrectAnswerJson()), question.getExplanation(), question.getMarks(),
                question.getNegativeMarks(), question.getDifficulty(), question.getTags(),
                question.getDisplayOrder());
    }

    private AssessmentDtos.StudentAssessment studentAssessmentView(Assessment assessment, User student) {
        List<AssessmentQuestion> questions = questionsOf(assessment);
        long used = attemptRepository.countByAssessmentAndStudent(assessment, student);
        AssessmentAttempt latest = attemptRepository
                .findByAssessmentAndStudentOrderByAttemptNumberDesc(assessment, student).stream().findFirst().orElse(null);
        LocalDateTime now = LocalDateTime.now();
        String availability;
        if (assessment.getAvailableFrom() != null && now.isBefore(assessment.getAvailableFrom())) availability = "UPCOMING";
        else if (assessment.getAvailableUntil() != null && now.isAfter(assessment.getAvailableUntil())) availability = "CLOSED";
        else availability = "OPEN";
        int max = assessment.getMaxAttempts() == null ? 1 : assessment.getMaxAttempts();
        boolean canStart = "OPEN".equals(availability) && used < max;
        return new AssessmentDtos.StudentAssessment(assessment.getId(), assessment.getTitle(),
                assessment.getDescription(), assessment.getInstructions(), assessment.getDurationMinutes(),
                assessment.getPassingMarks(), totalMarks(questions), max, used,
                assessment.getAvailableFrom(), assessment.getAvailableUntil(), availability, canStart,
                latest == null ? null : latest.getStatus().name(), latest == null ? null : latest.getPercentage());
    }

    private AssessmentDtos.Attempt attemptView(AssessmentAttempt attempt) {
        List<AssessmentDtos.AttemptQuestion> questions = orderedQuestions(attempt).stream()
                .map(question -> new AssessmentDtos.AttemptQuestion(question.getId(), question.getType().name(),
                        question.getPrompt(), fromJsonList(question.getOptionsJson()), question.getMarks(),
                        question.getDisplayOrder()))
                .toList();
        List<AssessmentDtos.SavedAnswer> savedAnswers = answerRepository.findByAttempt(attempt).stream()
                .map(answer -> new AssessmentDtos.SavedAnswer(answer.getQuestion().getId(),
                        fromJsonList(answer.getSelectedOptionsJson()), answer.getAnswerText(),
                        answer.getMarkedForReview()))
                .toList();
        return new AssessmentDtos.Attempt(attempt.getId(), attempt.getAssessment().getId(),
                attempt.getAssessment().getTitle(), attempt.getAttemptNumber(), attempt.getStatus().name(),
                attempt.getStartedAt(), attempt.getDeadlineAt(), attempt.getSubmittedAt(), attempt.getScore(),
                attempt.getTotalMarks(), attempt.getPercentage(), attempt.getPassed(),
                attempt.getGradingStatus(), questions, savedAnswers);
    }

    private List<AssessmentQuestion> orderedQuestions(AssessmentAttempt attempt) {
        List<AssessmentQuestion> all = questionsOf(attempt.getAssessment());
        if (attempt.getQuestionOrder() == null || attempt.getQuestionOrder().isBlank()) {
            return all;
        }
        Map<Long, AssessmentQuestion> byId = all.stream()
                .collect(Collectors.toMap(AssessmentQuestion::getId, Function.identity()));
        List<AssessmentQuestion> ordered = new ArrayList<>();
        for (String value : attempt.getQuestionOrder().split(",")) {
            try {
                AssessmentQuestion question = byId.get(Long.parseLong(value.trim()));
                if (question != null) ordered.add(question);
            } catch (NumberFormatException ignored) {
                // Ignore malformed order entries.
            }
        }
        for (AssessmentQuestion question : all) {
            if (!ordered.contains(question)) ordered.add(question);
        }
        return ordered;
    }

    private AssessmentDtos.AttemptResult resultView(AssessmentAttempt attempt, boolean includeDetails) {
        List<AssessmentDtos.ResultAnswer> answers = new ArrayList<>();
        if (includeDetails) {
            Map<Long, AssessmentAnswer> byQuestion = answerRepository.findByAttempt(attempt).stream()
                    .collect(Collectors.toMap(answer -> answer.getQuestion().getId(), Function.identity()));
            for (AssessmentQuestion question : orderedQuestions(attempt)) {
                AssessmentAnswer answer = byQuestion.get(question.getId());
                answers.add(new AssessmentDtos.ResultAnswer(question.getId(), question.getPrompt(),
                        question.getType().name(), fromJsonList(question.getOptionsJson()),
                        answer == null ? List.of() : fromJsonList(answer.getSelectedOptionsJson()),
                        answer == null ? null : answer.getAnswerText(),
                        answer == null ? null : answer.getCorrect(),
                        answer == null ? null : answer.getMarksAwarded(), question.getMarks(),
                        answer == null ? null : answer.getFeedback(), question.getExplanation(),
                        fromJsonList(question.getCorrectAnswerJson())));
            }
        }
        return new AssessmentDtos.AttemptResult(attempt.getId(), attempt.getAttemptNumber(),
                attempt.getStatus().name(), attempt.getScore(), attempt.getTotalMarks(),
                attempt.getPercentage(), attempt.getPassed(), attempt.getGradingStatus(),
                attempt.getSubmittedAt(), includeDetails, answers);
    }

    private AssessmentDtos.BankItem bankItemView(QuestionBankItem item) {
        return new AssessmentDtos.BankItem(item.getId(), item.getType().name(), item.getPrompt(),
                fromJsonList(item.getOptionsJson()), fromJsonList(item.getCorrectAnswerJson()),
                item.getExplanation(), item.getMarks(), item.getNegativeMarks(), item.getDifficulty(),
                item.getTags());
    }

    private String toJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize answer data", ex);
        }
    }

    private List<String> fromJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() { });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
