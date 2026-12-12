package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** Student submission payload for TEXT, CODE or LINK work. */
public record AssignmentSubmissionRequest(
        @NotBlank(message = "Submission type is required") String submissionType,
        String content,
        String codeContent,
        String externalUrl) {
}
