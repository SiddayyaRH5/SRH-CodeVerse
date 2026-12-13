package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.source.JobSourceVerifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Expires postings after the 14-day policy.
 *
 * Policy: a PUBLISHED job expires when its expiresAt (discovery + 14 days) has
 * passed, unless a source verifier confirms it is still open. If the verifier
 * confirms closure, it expires immediately. Applications, interviews and
 * application status history are never touched: expiry only changes the job status.
 */
@Service
public class JobExpiryService {

    private final JobPostingRepository jobPostingRepository;
    private final JobSourceVerifier verifier;

    public JobExpiryService(JobPostingRepository jobPostingRepository, JobSourceVerifier verifier) {
        this.jobPostingRepository = jobPostingRepository;
        this.verifier = verifier;
    }

    @Scheduled(cron = "${job.expiry.cron:0 30 6 * * *}", zone = "Asia/Kolkata")
    public void scheduledExpiry() {
        expireStaleJobs();
    }

    @Transactional
    public int expireStaleJobs() {
        LocalDateTime now = LocalDateTime.now();
        List<JobPosting> candidates = jobPostingRepository
                .findByStatusAndExpiresAtBefore(JobStatus.PUBLISHED, now);
        int expired = 0;
        for (JobPosting job : candidates) {
            JobSourceVerifier.State state;
            try {
                state = verifier.verify(job);
            } catch (Exception ex) {
                state = JobSourceVerifier.State.UNAVAILABLE;
            }
            job.setLastVerifiedAt(now);
            job.setLastVerificationResult(state.name());
            if (state == JobSourceVerifier.State.OPEN) {
                jobPostingRepository.save(job);
                continue;
            }
            if (state == JobSourceVerifier.State.UNAVAILABLE) {
                // Temporary source failure: never expire a valid posting because of it.
                jobPostingRepository.save(job);
                continue;
            }
            // CLOSED expires immediately; UNKNOWN follows the documented 14-day policy.
            job.setStatus(JobStatus.EXPIRED);
            jobPostingRepository.save(job);
            expired++;
        }
        return expired;
    }

    /** Expires a job whose source confirmed closure, regardless of the 14-day window. */
    @Transactional
    public void expireIfClosed(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId).orElse(null);
        if (job == null || job.getStatus() != JobStatus.PUBLISHED) return;
        JobSourceVerifier.State state;
        try {
            state = verifier.verify(job);
        } catch (Exception ex) {
            state = JobSourceVerifier.State.UNAVAILABLE;
        }
        job.setLastVerifiedAt(LocalDateTime.now());
        job.setLastVerificationResult(state.name());
        if (state == JobSourceVerifier.State.CLOSED) {
            job.setStatus(JobStatus.EXPIRED);
        }
        jobPostingRepository.save(job);
    }
}
