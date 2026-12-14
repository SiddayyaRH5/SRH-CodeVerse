package com.srhcodeverse.backend.jobs.service;

/**
 * Thrown when a guarded ingestion write is attempted without valid ownership of
 * the distributed lock row (missing row, different owner, or expired lease).
 *
 * <p>The exception is raised from inside the same database transaction that
 * holds the pessimistic lock on the lock row, so the associated write is rolled
 * back atomically. A stale worker must never write jobs or run state after a
 * newer worker has taken the lease.</p>
 */
public class JobIngestionOwnershipException extends RuntimeException {

    public JobIngestionOwnershipException(String message) {
        super(message);
    }
}
