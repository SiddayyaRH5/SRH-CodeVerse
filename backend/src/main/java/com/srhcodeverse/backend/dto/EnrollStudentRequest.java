package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Enroll an existing student by username or email. */
public record EnrollStudentRequest(
        @NotBlank(message = "Student username or email is required")
        @Size(max = 320, message = "Identifier is too long")
        String identifier) {
}
