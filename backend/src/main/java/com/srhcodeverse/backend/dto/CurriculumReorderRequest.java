package com.srhcodeverse.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Complete reorder payload. moduleIds must list every module of the course once,
 * and lessons must list every module (with all of its lessons, in the new order).
 * Listing a lesson under a different module moves it there.
 */
public record CurriculumReorderRequest(
        @NotEmpty(message = "moduleIds is required") List<Long> moduleIds,
        @Valid List<ModuleLessons> lessons) {

    public record ModuleLessons(
            @NotNull(message = "moduleId is required") Long moduleId,
            List<Long> lessonIds) {
    }
}
