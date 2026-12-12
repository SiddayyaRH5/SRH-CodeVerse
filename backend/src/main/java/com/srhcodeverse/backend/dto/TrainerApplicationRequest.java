package com.srhcodeverse.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Trainer application payload. The submitted role is never accepted from the client. */
@Data
public class TrainerApplicationRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 80, message = "Full name must be 2-80 characters")
    private String fullName;

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 30, message = "Username must be 3-30 characters")
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;

    @NotBlank(message = "Confirm password is required")
    private String confirmPassword;

    @NotBlank(message = "Professional headline is required")
    @Size(max = 200, message = "Professional headline must be at most 200 characters")
    private String professionalHeadline;

    @NotBlank(message = "Biography is required")
    private String biography;

    @NotBlank(message = "Areas of expertise are required")
    private String areasOfExpertise;

    private String teachingExperience;

    private String qualifications;

    @Size(max = 500, message = "LinkedIn URL must be at most 500 characters")
    private String linkedinUrl;

    @Size(max = 500, message = "GitHub URL must be at most 500 characters")
    private String githubUrl;

    @Size(max = 500, message = "Portfolio URL must be at most 500 characters")
    private String portfolioUrl;
}
