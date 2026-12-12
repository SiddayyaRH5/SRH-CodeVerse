package com.srhcodeverse.backend.dto;

import java.util.List;

/** Trainer-facing curriculum view: modules with their ordered lessons. */
public record CurriculumResponse(
        String courseSlug,
        String courseTitle,
        String courseStatus,
        int totalLessons,
        List<ModuleView> modules) {

    public record ModuleView(
            Long id,
            String title,
            String description,
            int order,
            long lessonCount,
            List<LessonView> lessons) {
    }

    public record LessonView(
            Long id,
            Long moduleId,
            String title,
            String description,
            String type,
            int order,
            Integer estimatedMinutes,
            String videoUrl,
            String lessonContent,
            String codeExample,
            String exercise,
            String quiz,
            String learningObjectives,
            String commonMistakes,
            String expectedOutput,
            String resources) {
    }
}
