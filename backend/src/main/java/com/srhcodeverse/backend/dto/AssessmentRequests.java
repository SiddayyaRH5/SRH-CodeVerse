package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/** Request payloads for assessment management, attempts and the question bank. */
public final class AssessmentRequests {

    private AssessmentRequests() {
    }

    public record AssessmentConfig(
            @NotBlank(message = "Title is required") String title,
            @NotBlank(message = "Description is required") String description,
            String instructions,
            Long lessonId,
            @NotNull(message = "Duration is required") @Min(value = 1, message = "Duration must be at least 1 minute")
            Integer durationMinutes,
            @NotNull(message = "Passing marks is required") @Min(value = 0, message = "Passing marks cannot be negative")
            Integer passingMarks,
            @Min(value = 1, message = "At least one attempt must be allowed") Integer maxAttempts,
            LocalDateTime availableFrom,
            LocalDateTime availableUntil,
            String resultVisibility,
            Boolean randomizeQuestions) {
    }

    public record Question(
            @NotBlank(message = "Question type is required") String type,
            @NotBlank(message = "Question prompt is required") String prompt,
            List<String> options,
            List<String> correctAnswer,
            String explanation,
            @NotNull(message = "Marks are required") @Min(value = 1, message = "Marks must be positive")
            Integer marks,
            @Min(value = 0, message = "Negative marks cannot be negative") Integer negativeMarks,
            String difficulty,
            String tags) {
    }

    public record Answer(
            @NotNull(message = "Question is required") Long questionId,
            List<String> selectedOptions,
            String answerText,
            Boolean markedForReview) {
    }

    public record Grade(
            @Min(value = 0, message = "Marks cannot be negative") Integer marksAwarded,
            String feedback) {
    }

    public record Reorder(@NotEmpty(message = "questionIds is required") List<Long> questionIds) {
    }

    public record BankItem(
            @NotBlank(message = "Question type is required") String type,
            @NotBlank(message = "Question prompt is required") String prompt,
            List<String> options,
            List<String> correctAnswer,
            String explanation,
            @NotNull @Min(value = 1, message = "Marks must be positive") Integer marks,
            @Min(value = 0, message = "Negative marks cannot be negative") Integer negativeMarks,
            String difficulty,
            String tags) {
    }
}
