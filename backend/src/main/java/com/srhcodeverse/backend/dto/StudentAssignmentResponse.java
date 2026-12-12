package com.srhcodeverse.backend.dto;

import java.time.LocalDateTime;

/** Student view of a published assignment. */
public record StudentAssignmentResponse(
        Long id,
        String title,
        String description,
        String instructions,
        Integer maxMarks,
        Integer passingMarks,
        LocalDateTime startAt,
        LocalDateTime dueAt,
        Boolean lateSubmissionAllowed,
        String allowedSubmissionTypes,
        String resourceReferences,
        String status,
        Integer maxAttempts,
        long attemptsUsed,
        boolean canSubmit,
        String deadlineState,
        AssignmentSubmissionResponse latestSubmission) {
}
