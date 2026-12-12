package com.srhcodeverse.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** A single assignment submission attempt, optionally with its grading history. */
public record AssignmentSubmissionResponse(
        Long id,
        Long assignmentId,
        String assignmentTitle,
        Long studentId,
        String studentUsername,
        Integer attemptNumber,
        String submissionType,
        String content,
        String codeContent,
        String externalUrl,
        LocalDateTime submittedAt,
        Boolean late,
        String status,
        Integer marksAwarded,
        Integer maxMarks,
        String feedback,
        String gradedBy,
        LocalDateTime gradedAt,
        List<GradeRecordView> gradeHistory) {

    public record GradeRecordView(Integer marksAwarded, String feedback, String status,
                                  String gradedBy, LocalDateTime gradedAt) {
    }
}
