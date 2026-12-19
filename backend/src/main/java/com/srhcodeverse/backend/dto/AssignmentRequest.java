package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** Create/update payload for a trainer assignment. */
public record AssignmentRequest(
        @NotBlank(message = "Title is required") @Size(max = 200, message = "Title must be at most 200 characters")
        String title,
        @NotBlank(message = "Description is required") String description,
        String instructions,
        Long lessonId,
        @NotNull(message = "Maximum marks is required") @Min(value = 1, message = "Maximum marks must be at least 1")
        Integer maxMarks,
        @NotNull(message = "Passing marks is required") @Min(value = 0, message = "Passing marks cannot be negative")
        Integer passingMarks,
        LocalDateTime startAt,
        LocalDateTime dueAt,
        Boolean lateSubmissionAllowed,
        String allowedSubmissionTypes,
        String resourceReferences,
        @Min(value = 1, message = "At least one attempt must be allowed") Integer maxAttempts) {
}
