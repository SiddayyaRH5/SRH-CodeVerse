package com.srhcodeverse.backend.entity;

/** Lifecycle of a trainer application. Only APPROVED trainers can log in as trainers. */
public enum TrainerApplicationStatus {
    PENDING_APPROVAL,
    APPROVED,
    REJECTED
}
