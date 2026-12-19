package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.repository.CourseLessonRepository;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Single source of truth for course completion math, shared by student and trainer views.
 *
 * Rules:
 * - The denominator is the actual lesson set of the course, not cached metadata.
 * - Only ids of lessons that still exist count; deleted/moved ids are ignored.
 * - Duplicate ids are collapsed (the completion list is a set).
 * - Percentages are clamped to 0..100 and a course with no lessons is 0%.
 *
 * Completion semantics are unchanged: a lesson is complete when its id appears in
 * CourseProgress.completedLessonIds.
 */
@Component
public class CourseProgressCalculator {

    private final CourseLessonRepository lessonRepository;

    public CourseProgressCalculator(CourseLessonRepository lessonRepository) {
        this.lessonRepository = lessonRepository;
    }

    public ProgressSummary summarize(Course course, CourseProgress progress) {
        return summarize(lessonRepository.findByCourseOrderByModuleOrderAscLessonOrderAsc(course), progress);
    }

    public ProgressSummary summarize(List<CourseLesson> lessons, CourseProgress progress) {
        Set<Long> validLessonIds = lessons.stream().map(CourseLesson::getId).collect(Collectors.toSet());
        Set<Long> completed = parseCompletedLessonIds(progress);
        completed.retainAll(validLessonIds);

        int total = lessons.size();
        int done = completed.size();
        int percent = total == 0 ? 0 : (int) Math.round(done * 100.0 / total);
        percent = Math.max(0, Math.min(100, percent));

        String status;
        if (total == 0) {
            status = "NO_CURRICULUM";
        } else if (done == 0) {
            status = "NOT_STARTED";
        } else if (done >= total) {
            status = "COMPLETED";
        } else {
            status = "IN_PROGRESS";
        }
        return new ProgressSummary(total, done, Math.max(0, total - done), percent, status, completed);
    }

    public Set<Long> parseCompletedLessonIds(CourseProgress progress) {
        Set<Long> ids = new LinkedHashSet<>();
        if (progress == null || progress.getCompletedLessonIds() == null
                || progress.getCompletedLessonIds().isBlank()) {
            return ids;
        }
        for (String value : progress.getCompletedLessonIds().split(",")) {
            try {
                ids.add(Long.parseLong(value.trim()));
            } catch (NumberFormatException ignored) {
                // Ignore malformed values instead of failing the whole page.
            }
        }
        return ids;
    }

    public record ProgressSummary(int totalLessons, int completedLessons, int remainingLessons,
                                  int progressPercent, String status, Set<Long> completedLessonIds) {
        public ProgressSummary {
            completedLessonIds = completedLessonIds == null ? new HashSet<>() : Set.copyOf(completedLessonIds);
        }
    }
}
