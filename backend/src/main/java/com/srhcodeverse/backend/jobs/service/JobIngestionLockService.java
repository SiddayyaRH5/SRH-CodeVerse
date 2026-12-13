package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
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
 * - The lease (default 15 minutes) makes crashed runs recoverable: an expired
 *   lease can be taken over by another instance.
 * - Acquisition uses a row lock (SELECT ... FOR UPDATE) plus the primary key to
 *   make the insert race safe.
 * - Release only clears the row when the caller still owns it.
 */
@Service
public class JobIngestionLockService {

    public static final String INGESTION_LOCK = "job-ingestion";
    private static final Duration LEASE = Duration.ofMinutes(15);

    private final JobIngestionLockRepository repository;
    private final TransactionTemplate transactionTemplate;

    public JobIngestionLockService(JobIngestionLockRepository repository,
                                   PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /** Returns the owner id when the lock was acquired, empty when it is held elsewhere. */
    public Optional<String> acquire(String lockName) {
        String owner = UUID.randomUUID().toString();
        try {
            Boolean acquired = transactionTemplate.execute(status -> {
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime expiresAt = now.plus(LEASE);
                // Atomic conditional update: exactly one instance can take an expired or
                // missing lease, even when several instances race at the same moment.
                if (repository.takeover(lockName, owner, now, expiresAt) == 1) {
                    return true;
                }
                if (repository.existsById(lockName)) {
                    return false;
                }
                repository.saveAndFlush(JobIngestionLock.builder()
                        .lockName(lockName).ownerId(owner)
                        .acquiredAt(now).expiresAt(expiresAt)
                        .build());
                return true;
            });
            return Boolean.TRUE.equals(acquired) ? Optional.of(owner) : Optional.empty();
        } catch (DataIntegrityViolationException ex) {
            // Another instance inserted the row first.
            return Optional.empty();
        }
    }
    public void release(String lockName, String owner) {
        if (owner == null) return;
        transactionTemplate.executeWithoutResult(status ->
                repository.findForUpdate(lockName).ifPresent(lock -> {
                    if (owner.equals(lock.getOwnerId())) {
                        repository.delete(lock);
                    }
                }));
    }

    /** Extends the lease while a long run is still active. */
    public boolean renew(String lockName, String owner) {
        Boolean renewed = transactionTemplate.execute(status -> {
            JobIngestionLock lock = repository.findForUpdate(lockName).orElse(null);
            if (lock == null || !owner.equals(lock.getOwnerId())) return false;
            lock.setExpiresAt(LocalDateTime.now().plus(LEASE));
            repository.saveAndFlush(lock);
            return true;
        });
        return Boolean.TRUE.equals(renewed);
    }
}
