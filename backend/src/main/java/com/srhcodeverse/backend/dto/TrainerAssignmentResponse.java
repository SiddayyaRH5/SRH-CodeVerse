package com.srhcodeverse.backend.dto;

import java.time.LocalDateTime;

/** Trainer view of an assignment with submission counters. */
public record TrainerAssignmentResponse(
        Long id,
        String courseSlug,
        String title,
        String description,
        String instructions,
        Long lessonId,
        String lessonTitle,
        Integer maxMarks,
        Integer passingMarks,
        LocalDateTime startAt,
        LocalDateTime dueAt,
        Boolean lateSubmissionAllowed,
        String allowedSubmissionTypes,
        String resourceReferences,
        String status,
        Integer maxAttempts,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        long submissionCount,
        long gradedCount,
        long pendingCount) {
}
