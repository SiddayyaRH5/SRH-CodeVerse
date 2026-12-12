package com.srhcodeverse.backend.dto;

import lombok.Data;

/** Optional reviewer note when an administrator approves or rejects an application. */
@Data
public class TrainerApplicationReviewRequest {
    private String note;
}
