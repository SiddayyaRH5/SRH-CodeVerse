package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.entity.JobIngestionRun;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.repository.JobIngestionRunRepository;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Owns every database write performed by the ingestion worker.
 *
 * <p>Each public method is an independent, short database transaction. Inside a
 * transaction the following sequence is executed atomically:</p>
 *
 * <ol>
 *   <li>{@code SELECT ... FOR UPDATE} on the distributed lock row;</li>
 *   <li>reject a missing lock row;</li>
 *   <li>verify the caller still owns the row;</li>
 *   <li>read the database clock and reject an expired lease;</li>
 *   <li>perform the guarded job/run write;</li>
 *   <li>commit (or roll back on any failure) while still holding the row lock.</li>
 * </ol>
 *
 * <p>Ownership validation and the write therefore always share one transaction.
 * The service deliberately uses {@link TransactionTemplate} rather than
 * {@code @Transactional} so the transaction boundary cannot be lost to
 * self-invocation or to a proxy that is bypassed; it also keeps the lock-row
 * transaction limited to the write itself. Provider HTTP calls never happen
 * here, so the distributed lock row is never held across network I/O.</p>
 */
@Service
public class JobIngestionWriteService {

    private static final Logger log = LoggerFactory.getLogger(JobIngestionWriteService.class);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    public static final String LOCK_NAME = JobIngestionLockService.INGESTION_LOCK;

    private final JobIngestionLockRepository lockRepository;
    private final JobIngestionRunRepository runRepository;
    private final JobPostingRepository jobPostingRepository;
    private final DatabaseClock databaseClock;
    private final TransactionTemplate transactionTemplate;

    public JobIngestionWriteService(JobIngestionLockRepository lockRepository,
                                    JobIngestionRunRepository runRepository,
                                    JobPostingRepository jobPostingRepository,
                                    DatabaseClock databaseClock,
                                    PlatformTransactionManager transactionManager) {
        this.lockRepository = lockRepository;
        this.runRepository = runRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.databaseClock = databaseClock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        // REQUIRED is correct: runIngestion() is intentionally not transactional, so
        // each call starts its own short transaction instead of joining a long one.
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
    }

    /** Outcome of a single guarded job write. */
    public enum JobWriteOutcome { INSERTED, DUPLICATE }

    /** Outcome plus whether the duplicate's fields actually changed. */
    public record JobWriteResult(JobWriteOutcome outcome, boolean changed) {
    }

    /** Values written when a run finishes successfully (SUCCESS or PARTIAL). */
    public record RunCompletion(String status, int discovered, int published,
                                int duplicates, int rejected, String sourceStatsJson) {
    }

    /** Persist the initial RUNNING row for a newly acquired run. */
    public JobIngestionRun startRun(String owner, String triggerType) {
        return protectedWrite(owner, "persist initial ingestion run", lock -> runRepository.save(
                JobIngestionRun.builder()
                        .runId(java.util.UUID.randomUUID().toString())
                        .triggerType(triggerType)
                        .status("RUNNING")
                        .startedAt(LocalDateTime.now(IST))
                        .build()));
    }

    /**
     * Insert a new posting or update an existing one with the same dedupe key.
     * The existence check, ownership validation and the write are one transaction,
     * so two workers cannot both insert the same posting.
     */
    public JobWriteResult persistJob(String owner, String dedupeKey,
                                     Supplier<JobPosting> insertFactory,
                                     Function<JobPosting, Boolean> updateMutator) {
        return protectedWrite(owner, "persist job " + dedupeKey, lock -> {
            // Lock the existing posting row (when present) for the duration of this
            // short transaction. Expiry transitions the same row with a conditional
            // UPDATE, so the two writers serialize: either we observe a committed
            // EXPIRED row (and the terminal-state guard below refuses to mutate it)
            // or expiry waits for our commit. A stale snapshot can no longer revive it.
            Optional<JobPosting> existing = jobPostingRepository.findByDedupeKeyForUpdate(dedupeKey);
            if (existing.isEmpty()) {
                jobPostingRepository.save(insertFactory.get());
                return new JobWriteResult(JobWriteOutcome.INSERTED, true);
            }
            JobPosting job = existing.get();
            // Terminal states must never be revived by ingestion, regardless of what
            // the caller's mutator would do. This guard runs under the same row lock
            // as the read, so a concurrent expiry that already committed is observed
            // here and the posting is left untouched.
            if (job.getStatus() != JobStatus.PUBLISHED && job.getStatus() != JobStatus.DRAFT) {
                return new JobWriteResult(JobWriteOutcome.DUPLICATE, false);
            }
            boolean changed = Boolean.TRUE.equals(updateMutator.apply(job));
            // Always save so lastVerifiedAt / experienceCategory refreshes even when
            // the source payload did not change any externally visible field.
            jobPostingRepository.save(job);
            return new JobWriteResult(JobWriteOutcome.DUPLICATE, changed);
        });
    }

    /** Finalize a run as SUCCESS/PARTIAL. Rejected after ownership is lost. */
    public JobIngestionRun completeRun(String owner, Long runId, RunCompletion completion) {
        return protectedWrite(owner, "finalize ingestion run " + runId, lock -> {
            JobIngestionRun run = runRepository.findById(runId)
                    .orElseThrow(() -> new IllegalStateException("Ingestion run disappeared: " + runId));
            run.setDiscovered(completion.discovered());
            run.setPublished(completion.published());
            run.setDuplicates(completion.duplicates());
            run.setRejected(completion.rejected());
            run.setStatus(completion.status());
            run.setFinishedAt(LocalDateTime.now(IST));
            run.setSourceStatsJson(completion.sourceStatsJson());
            return runRepository.save(run);
        });
    }

    /**
     * Finalize a run as FAILED, but only while ownership is still valid. A stale
     * worker's failure write is rejected by the same atomic ownership check as any
     * other write, so it cannot overwrite a newer worker's run state.
     */
    public void failRun(String owner, Long runId, String errorMessage) {
        protectedWrite(owner, "fail ingestion run " + runId, lock -> {
            JobIngestionRun run = runRepository.findById(runId)
                    .orElseThrow(() -> new IllegalStateException("Ingestion run disappeared: " + runId));
            run.setStatus("FAILED");
            run.setErrorMessage(errorMessage);
            run.setFinishedAt(LocalDateTime.now(IST));
            return runRepository.save(run);
        });
    }

    /**
     * Acquire the lock row pessimistically, verify ownership and lease validity
     * using the database clock, run the guarded write, then commit/roll back.
     */
    private <T> T protectedWrite(String owner, String operation, Function<JobIngestionLock, T> write) {
        if (owner == null || owner.isBlank()) {
            throw new JobIngestionOwnershipException("No ingestion lock owner supplied for: " + operation);
        }
        return transactionTemplate.execute(status -> {
            JobIngestionLock lock = lockRepository.findForUpdate(LOCK_NAME)
                    .orElseThrow(() -> new JobIngestionOwnershipException(
                            "Ingestion lock row is missing; refusing to " + operation));
            if (!owner.equals(lock.getOwnerId())) {
                throw new JobIngestionOwnershipException(
                        "Ingestion lock is owned by another worker; refusing to " + operation);
            }
            LocalDateTime now = databaseClock.now();
            if (lock.getExpiresAt().isBefore(now)) {
                throw new JobIngestionOwnershipException(
                        "Ingestion lease expired at " + lock.getExpiresAt() + " (database time " + now
                                + "); refusing to " + operation);
            }
            log.debug("Guarded write '{}' for owner {} (lease valid until {})", operation, owner, lock.getExpiresAt());
            return write.apply(lock);
        });
    }
}
