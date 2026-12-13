package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface JobIngestionLockRepository extends JpaRepository<JobIngestionLock, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from JobIngestionLock l where l.lockName = :name")
    Optional<JobIngestionLock> findForUpdate(@Param("name") String name);

    /** Atomic takeover of an expired lease; returns 1 only for the winning instance. */
    @Modifying(flushAutomatically = true)
    @Query("update JobIngestionLock l set l.ownerId = :owner, l.acquiredAt = :now, l.expiresAt = :expiresAt "
            + "where l.lockName = :name and l.expiresAt < :now")
    int takeover(@Param("name") String name, @Param("owner") String owner,
                  @Param("now") java.time.LocalDateTime now, @Param("expiresAt") java.time.LocalDateTime expiresAt);
}
