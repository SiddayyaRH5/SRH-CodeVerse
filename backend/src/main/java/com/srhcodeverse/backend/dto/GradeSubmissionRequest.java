package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.Min;

/** Trainer grading payload. requestResubmission=true ignores marks for the status change. */
public record GradeSubmissionRequest(
        @Min(value = 0, message = "Marks cannot be negative") Integer marksAwarded,
        String feedback,
        Boolean requestResubmission) {
}
