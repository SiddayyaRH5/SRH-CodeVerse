package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Create/update payload for a lesson. Only fields the existing CourseLesson
 * entity already supports are accepted; the lesson type is derived, not stored.
 */
public record CurriculumLessonRequest(
        @NotNull(message = "Module is required") Long moduleId,
        @NotBlank(message = "Lesson title is required")
        @Size(max = 255, message = "Lesson title must be at most 255 characters")
        String title,
        @NotBlank(message = "Lesson description is required") String description,
        String lessonContent,
        @Size(max = 1000, message = "Video URL must be at most 1000 characters") String videoUrl,
        String codeExample,
        String exercise,
        String quiz,
        String learningObjectives,
        String commonMistakes,
        String expectedOutput,
        String resources,
        @Min(value = 0, message = "Estimated minutes must not be negative") Integer estimatedMinutes) {
}
