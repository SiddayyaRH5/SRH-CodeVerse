package com.srhcodeverse.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Course-specific progress for one enrolled student. */
public record TrainerStudentProgressResponse(
        StudentInfo student,
        EnrollmentInfo enrollment,
        ProgressOverview progress,
        List<ModuleProgress> modules) {

    public record StudentInfo(Long id, String username, String email, LocalDateTime joinedAt) {
    }

    /**
     * enrolledAt is null because CourseProgress stores no enrollment timestamp; it is
     * exposed for contract clarity rather than filled with a guessed value.
     */
    public record EnrollmentInfo(boolean enrolled, LocalDateTime enrolledAt, Integer xpEarned,
                                 Long currentLessonId, LocalDateTime lastProgressAt) {
    }

    public record ProgressOverview(int totalLessons, int completedLessons, int remainingLessons,
                                   int progressPercent, String status) {
    }

    public record ModuleProgress(Long moduleId, String moduleName, int moduleOrder,
                                 List<LessonProgress> lessons) {
    }

    public record LessonProgress(Long lessonId, String title, int lessonOrder, boolean completed,
                                 boolean current, Integer estimatedMinutes) {
    }
}
