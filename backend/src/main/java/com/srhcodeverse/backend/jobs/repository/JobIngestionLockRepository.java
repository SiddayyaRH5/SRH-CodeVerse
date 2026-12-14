package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface JobIngestionLockRepository extends JpaRepository<JobIngestionLock, String> {

    /**
     * Database-authoritative current timestamp, used for every lease decision.
     * {@code LOCALTIMESTAMP(6)} is supported by both MySQL 8.4 and H2 2.x,
     * keeps microsecond precision, and returns a timezone-less timestamp.
     */
    @Query(value = "select localtimestamp(6)", nativeQuery = true)
    LocalDateTime currentTimestamp();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from JobIngestionLock l where l.lockName = :name")
    Optional<JobIngestionLock> findForUpdate(@Param("name") String name);

    /**
     * Atomic seed of an already-expired lock row. A real INSERT is required here:
     * {@code save()} treats an assigned String id as an existing entity and issues a
     * merge, which can overwrite another instance's freshly acquired lease instead
     * of failing on the primary key. Returns 1 when the row was created.
     */
    @Modifying
    @Query(value = "insert into job_ingestion_locks (lock_name, owner_id, acquired_at, expires_at) "
            + "values (:name, 'unowned', :past, :past)", nativeQuery = true)
    int insertExpiredLock(@Param("name") String name, @Param("past") LocalDateTime past);

    /** Atomic takeover of an expired lease; returns 1 only for the winning instance. */
    @Modifying(flushAutomatically = true)
    @Query("update JobIngestionLock l set l.ownerId = :owner, l.acquiredAt = :now, l.expiresAt = :expiresAt "
            + "where l.lockName = :name and l.expiresAt < :now")
    int takeover(@Param("name") String name, @Param("owner") String owner,
                 @Param("now") LocalDateTime now, @Param("expiresAt") LocalDateTime expiresAt);

    /** Releases only the caller's own lease by expiring it. */
    @Modifying(flushAutomatically = true)
    @Query("update JobIngestionLock l set l.expiresAt = :past where l.lockName = :name and l.ownerId = :owner")
    int release(@Param("name") String name, @Param("owner") String owner, @Param("past") LocalDateTime past);

    /**
     * Extends the lease only while the caller still owns a valid (unexpired) lease.
     * The {@code expiresAt >= :now} predicate is essential: without it a delayed
     * heartbeat could resurrect a lease that was already released (release only
     * moves {@code expiresAt} into the past and leaves {@code ownerId} intact) or
     * that had already expired. {@code now} must come from the database clock.
     */
    @Modifying(flushAutomatically = true)
    @Query("update JobIngestionLock l set l.expiresAt = :expiresAt "
            + "where l.lockName = :name and l.ownerId = :owner and l.expiresAt >= :now")
    int renew(@Param("name") String name, @Param("owner") String owner,
              @Param("now") LocalDateTime now, @Param("expiresAt") LocalDateTime expiresAt);
}
