package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SubmissionRequest {

    @NotBlank(message = "Code cannot be empty")
    @Size(max = 65_536, message = "Code exceeds the maximum allowed size of 64 KB")
    private String code;

    @Size(max = 20, message = "Invalid language")
    private String language = "java";
}