package com.srhcodeverse.backend.jobs.dto;

import com.srhcodeverse.backend.jobs.entity.ApplicationStatus;
import com.srhcodeverse.backend.jobs.entity.InterviewStatus;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class ApplicationDtos {

    private ApplicationDtos() {
    }

    public record ApplyRequest(
            Long resumeId,
            String coverLetter,
            Map<String, String> answers
    ) {
    }

    public record StatusUpdateRequest(
            @NotNull ApplicationStatus status,
            String publicNote
    ) {
    }

    public record NotesRequest(String notes) {
    }

    public record InterviewRequest(
            String interviewType,
            LocalDateTime scheduledAt,
            String timeZone,
            Integer durationMinutes,
            String meetingUrl,
            String location,
            String instructions
    ) {
    }

    public record InterviewUpdateRequest(
            InterviewStatus status,
            String feedback
    ) {
    }

    public record InterviewResponse(
            Long id,
            String interviewType,
            LocalDateTime scheduledAt,
            String timeZone,
            Integer durationMinutes,
            String meetingUrl,
            String location,
            String instructions,
            String status
    ) {
    }

    public record ApplicationSummary(
            Long id,
            Long jobId,
            String jobTitle,
            String companyName,
            String status,
            LocalDateTime appliedAt,
            LocalDateTime updatedAt
    ) {
    }

    public record StatusHistoryResponse(
            String previousStatus,
            String newStatus,
            String changedBy,
            String publicNote,
            LocalDateTime createdAt
    ) {
    }

    public record ApplicationDetail(
            Long id,
            Long jobId,
            String jobTitle,
            String companyName,
            String studentUsername,
            String studentEmail,
            String status,
            LocalDateTime appliedAt,
            LocalDateTime updatedAt,
            String coverLetter,
            Map<String, String> answers,
            Long resumeId,
            String resumeLabel,
            InterviewResponse interview,
            List<StatusHistoryResponse> history,
            String recruiterNotes,
            String interviewFeedback
    ) {
    }
}
