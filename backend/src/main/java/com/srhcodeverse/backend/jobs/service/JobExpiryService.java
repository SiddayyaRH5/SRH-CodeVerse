package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.source.JobSourceVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Expires postings after the 14-day policy.
 *
 * Policy: a PUBLISHED job expires when its expiresAt (discovery + 14 days) has
 * passed, unless a source verifier confirms it is still open. If the verifier
 * confirms closure, it expires immediately. Applications, interviews and
 * application status history are never touched: expiry only changes the job status.
 *
 * <p>Transaction boundaries are deliberately narrow:</p>
 * <ol>
 *   <li>candidate jobs are loaded in a short read-only transaction;</li>
 *   <li>the source verifier (which performs provider HTTP) runs with no
 *       transaction and therefore no database connection checked out;</li>
 *   <li>each result is persisted in its own short transaction using a
 *       conditional update that only touches a row that is still PUBLISHED.</li>
 * </ol>
 * The conditional update prevents a concurrent ingestion update (or another
 * expiry run) from being overwritten by a stale snapshot, and the update count
 * makes a concurrent state change explicit instead of silently losing it.
 */
@Service
public class JobExpiryService {

    private static final Logger log = LoggerFactory.getLogger(JobExpiryService.class);

    private final JobPostingRepository jobPostingRepository;
    private final JobSourceVerifier verifier;
    private final TransactionTemplate readTemplate;
    private final TransactionTemplate writeTemplate;
    private final boolean expiryEnabled;

    public JobExpiryService(JobPostingRepository jobPostingRepository,
                            JobSourceVerifier verifier,
                            PlatformTransactionManager transactionManager,
                            @org.springframework.beans.factory.annotation.Value("${job.expiry.enabled:false}") boolean expiryEnabled) {
        this.jobPostingRepository = jobPostingRepository;
        this.verifier = verifier;
        this.readTemplate = new TransactionTemplate(transactionManager);
        this.readTemplate.setReadOnly(true);
        this.writeTemplate = new TransactionTemplate(transactionManager);
        this.expiryEnabled = expiryEnabled;
    }

    @Scheduled(cron = "${job.expiry.cron:0 30 6 * * *}", zone = "Asia/Kolkata")
    public void scheduledExpiry() {
        if (!expiryEnabled) {
            log.debug("Scheduled job expiry skipped: job.expiry.enabled is false");
            return;
        }
        expireStaleJobs();
    }

    public int expireStaleJobs() {
        LocalDateTime now = LocalDateTime.now();
        // Short read transaction: never keep this connection while HTTP runs below.
        List<JobPosting> candidates = readTemplate.execute(status ->
                jobPostingRepository.findByStatusAndExpiresAtBefore(JobStatus.PUBLISHED, now));
        if (candidates == null || candidates.isEmpty()) {
            return 0;
        }

        int expired = 0;
        for (JobPosting job : candidates) {
            // Provider verification runs outside every transaction.
            JobSourceVerifier.State state = verifyOutsideTransaction(job);

            // CLOSED expires immediately; UNKNOWN follows the documented 14-day
            // policy (the candidate is already past expiresAt). OPEN and temporary
            // UNAVAILABLE never expire a valid posting.
            boolean shouldExpire = state == JobSourceVerifier.State.CLOSED
                    || state == JobSourceVerifier.State.UNKNOWN;
            JobStatus newStatus = shouldExpire ? JobStatus.EXPIRED : JobStatus.PUBLISHED;

            int updated = persistVerification(job.getId(), newStatus, state, now);
            if (updated == 1) {
                if (shouldExpire) {
                    expired++;
                }
            } else {
                // A concurrent writer changed the row since it was loaded; do not
                // overwrite that newer state. The next expiry run re-evaluates it.
                log.debug("Skipping expiry result for job {}: no longer PUBLISHED (state={})",
                        job.getId(), state);
            }
        }
        return expired;
    }

    /** Expires a job whose source confirmed closure, regardless of the 14-day window. */
    public void expireIfClosed(Long jobId) {
        // Short read transaction: capture the snapshot the verifier needs.
        JobPosting job = readTemplate.execute(status -> jobPostingRepository.findById(jobId).orElse(null));
        if (job == null || job.getStatus() != JobStatus.PUBLISHED) {
            return;
        }

        JobSourceVerifier.State state = verifyOutsideTransaction(job);
        JobStatus newStatus = state == JobSourceVerifier.State.CLOSED
                ? JobStatus.EXPIRED : JobStatus.PUBLISHED;
        int updated = persistVerification(jobId, newStatus, state, LocalDateTime.now());
        if (updated != 1) {
            log.debug("Skipping expireIfClosed for job {}: no longer PUBLISHED (state={})",
                    jobId, state);
        }
    }

    /** One short write transaction using a conditional, status-guarded update. */
    private int persistVerification(Long jobId, JobStatus newStatus,
                                    JobSourceVerifier.State state, LocalDateTime verifiedAt) {
        Integer updated = writeTemplate.execute(status -> jobPostingRepository.applyVerification(
                jobId, newStatus, JobStatus.PUBLISHED, verifiedAt, state.name()));
        return updated == null ? 0 : updated;
    }

    /** Never let a verifier exception escape as an expiry decision. */
    private JobSourceVerifier.State verifyOutsideTransaction(JobPosting job) {
        try {
            return verifier.verify(job);
        } catch (Exception ex) {
            // Temporary source failure: never expire a valid posting because of it.
            return JobSourceVerifier.State.UNAVAILABLE;
        }
    }
}
