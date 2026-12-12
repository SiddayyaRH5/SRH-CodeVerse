package com.srhcodeverse.backend.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** Safe view of a trainer application: never includes the password hash. */
@Data
@Builder
public class TrainerApplicationResponse {
    private Long id;
    private String fullName;
    private String username;
    private String email;
    private String professionalHeadline;
    private String areasOfExpertise;
    private String status;
    private String reviewNote;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
}
