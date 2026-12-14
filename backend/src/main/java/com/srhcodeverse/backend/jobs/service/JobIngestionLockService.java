package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Minimal database-backed distributed lock so multiple application instances
 * cannot ingest at the same time.
 *
 * - The lease (configurable, default 15 minutes) makes crashed runs recoverable:
 *   an expired lease can be taken over by another instance.
 * - Acquisition is decided by one conditional UPDATE plus the primary key, which
 *   keeps the absent-row insert race safe.
 * - Lease timestamps come from the database clock, so per-instance JVM clock skew
 *   cannot affect ownership decisions.
 * - Release only clears the row when the caller still owns it.
 */
@Service
public class JobIngestionLockService {

    public static final String INGESTION_LOCK = "job-ingestion";

    private final JobIngestionLockRepository repository;
    private final TransactionTemplate transactionTemplate;
    private final DatabaseClock databaseClock;
    private final Duration lease;

    public JobIngestionLockService(JobIngestionLockRepository repository,
                                   PlatformTransactionManager transactionManager,
                                   DatabaseClock databaseClock,
                                   @Value("${job.ingestion.lock.lease:PT15M}") Duration lease) {
        if (lease == null || lease.isZero() || lease.isNegative()) {
            throw new IllegalArgumentException("job.ingestion.lock.lease must be a positive duration");
        }
        this.repository = repository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.databaseClock = databaseClock;
        this.lease = lease;
    }

    /** Returns the owner id when the lock was acquired, empty when it is held elsewhere. */
    public Optional<String> acquire(String lockName) {
        String owner = UUID.randomUUID().toString();
        try {
            for (int round = 0; round < 2; round++) {
                Boolean won = transactionTemplate.execute(status -> {
                    LocalDateTime now = databaseClock.now();
                    // The single atomic ownership decision: only an expired lease can be taken.
                    return repository.takeover(lockName, owner, now, now.plus(lease)) == 1;
                });
                if (Boolean.TRUE.equals(won)) {
                    return Optional.of(owner);
                }
                seedExpiredLock(lockName);
            }
        } catch (CannotAcquireLockException e) {
            // H2 / database lock timeout during acquisition – treat as lock held elsewhere
            return Optional.empty();
        }
        return Optional.empty();
    }

    /**
     * Creates the lock row with an already expired lease when it is missing, so the
     * next conditional update is the only acquisition path. Concurrent seeds are safe:
     * the loser gets a duplicate-key error and retries the atomic update.
     */
    private void seedExpiredLock(String lockName) {
        try {
            transactionTemplate.executeWithoutResult(status -> {
                if (repository.existsById(lockName)) return;
                LocalDateTime past = databaseClock.now().minusDays(1);
                repository.insertExpiredLock(lockName, past);
            });
        } catch (DataIntegrityViolationException ignored) {
            // Another instance created the row first; the retried update decides.
        }
    }
    public void release(String lockName, String owner) {
        if (owner == null) return;
        transactionTemplate.executeWithoutResult(status ->
                repository.release(lockName, owner, databaseClock.now().minusDays(1)));
    }
    /** Extends the lease while a long run is still active. */
    public boolean renew(String lockName, String owner) {
        if (owner == null) return false;
        Boolean renewed = transactionTemplate.execute(status -> {
            LocalDateTime now = databaseClock.now();
            // The repository only extends an unexpired lease owned by this caller, so a
            // heartbeat that arrives after release/expiry cannot resurrect the lease.
            return repository.renew(lockName, owner, now, now.plus(lease)) == 1;
        });
        return Boolean.TRUE.equals(renewed);
    }

    /** Returns the lock row with pessimistic lock (SELECT ... FOR UPDATE), used to
     *  enforce that all guarded writes execute only while the worker owns the lock. */
    public Optional<JobIngestionLock> findForUpdate(String lockName) {
        return repository.findForUpdate(lockName);
    }
}
