package com.srhcodeverse.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Paginated, course-scoped student directory for a trainer. */
public record TrainerCourseStudentsResponse(
        List<StudentRow> items,
        int page,
        int size,
        long total,
        int totalPages,
        Stats stats) {

    public record StudentRow(
            Long id,
            String username,
            String email,
            int completedLessons,
            int totalLessons,
            int progressPercent,
            String status,
            Long currentLessonId,
            String currentLessonTitle,
            LocalDateTime lastProgressAt,
            Integer xpEarned) {
    }

    /** Course-wide statistics, computed from real enrollment rows before filtering. */
    public record Stats(
            long totalStudents,
            long started,
            long completed,
            long notStarted,
            int averageCompletionPercent) {
    }
}
