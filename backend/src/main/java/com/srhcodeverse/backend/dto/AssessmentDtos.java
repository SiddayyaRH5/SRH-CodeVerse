package com.srhcodeverse.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Response payloads for assessments, attempts, results and the question bank. */
public final class AssessmentDtos {

    private AssessmentDtos() {
    }

    public record TrainerAssessment(Long id, String courseSlug, String title, String description,
                                    String instructions, Long lessonId, Integer durationMinutes,
                                    Integer passingMarks, Integer totalMarks, Integer maxAttempts,
                                    LocalDateTime availableFrom, LocalDateTime availableUntil,
                                    String resultVisibility, Boolean resultsReleased,
                                    Boolean randomizeQuestions, String status, long questionCount,
                                    long attemptCount, LocalDateTime createdAt) {
    }

    public record TrainerQuestion(Long id, Long assessmentId, String type, String prompt,
                                  List<String> options, List<String> correctAnswer, String explanation,
                                  Integer marks, Integer negativeMarks, String difficulty, String tags,
                                  Integer displayOrder) {
    }

    public record StudentAssessment(Long id, String title, String description, String instructions,
                                    Integer durationMinutes, Integer passingMarks, Integer totalMarks,
                                    Integer maxAttempts, long attemptsUsed, LocalDateTime availableFrom,
                                    LocalDateTime availableUntil, String availability, boolean canStart,
                                    String lastAttemptStatus, Integer lastScorePercent) {
    }

    /** Student-facing question: never contains the answer key or explanation. */
    public record AttemptQuestion(Long id, String type, String prompt, List<String> options,
                                  Integer marks, Integer displayOrder) {
    }

    public record Attempt(Long id, Long assessmentId, String assessmentTitle, Integer attemptNumber,
                          String status, LocalDateTime startedAt, LocalDateTime deadlineAt,
                          LocalDateTime submittedAt, Integer score, Integer totalMarks,
                          Integer percentage, Boolean passed, String gradingStatus,
                          List<AttemptQuestion> questions, List<SavedAnswer> savedAnswers) {
    }

    public record SavedAnswer(Long questionId, List<String> selectedOptions, String answerText,
                              Boolean markedForReview) {
    }

    public record ResultAnswer(Long questionId, String prompt, String type, List<String> options,
                               List<String> selectedOptions, String answerText, Boolean correct,
                               Integer marksAwarded, Integer marks, String feedback,
                               String explanation, List<String> correctAnswer) {
    }

    public record AttemptResult(Long attemptId, Integer attemptNumber, String status, Integer score,
                                Integer totalMarks, Integer percentage, Boolean passed,
                                String gradingStatus, LocalDateTime submittedAt, boolean resultsVisible,
                                List<ResultAnswer> answers) {
    }

    public record BankItem(Long id, String type, String prompt, List<String> options,
                           List<String> correctAnswer, String explanation, Integer marks,
                           Integer negativeMarks, String difficulty, String tags) {
    }
}
