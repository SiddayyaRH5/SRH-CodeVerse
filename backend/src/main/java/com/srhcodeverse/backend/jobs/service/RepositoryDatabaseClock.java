package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Database-authoritative clock for the distributed ingestion lock. The timestamp
 * is read through the lock repository, so it participates in the same transaction
 * (and therefore the same database session) as the ownership decision.
 *
 * <p>Hibernate maps the database timestamp into a {@link LocalDateTime} in the
 * application JVM's zone; the same mapping is used when binding lease parameters,
 * so the database instant is preserved end to end. This clock is a database time
 * source, not a source of per-instance wall-clock time.</p>
 */
@Component
public class RepositoryDatabaseClock implements DatabaseClock {

    private final JobIngestionLockRepository repository;

    public RepositoryDatabaseClock(JobIngestionLockRepository repository) {
        this.repository = repository;
    }

    @Override
    public LocalDateTime now() {
        LocalDateTime now = repository.currentTimestamp();
        if (now == null) {
            throw new IllegalStateException("Database clock query returned no timestamp");
        }
        return now;
    }
}
