package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Create/update payload for a curriculum module. */
public record CurriculumModuleRequest(
        @NotBlank(message = "Module title is required")
        @Size(max = 255, message = "Module title must be at most 255 characters")
        String title,
        String description) {
}
