package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface JobIngestionLockRepository extends JpaRepository<JobIngestionLock, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from JobIngestionLock l where l.lockName = :name")
    Optional<JobIngestionLock> findForUpdate(@Param("name") String name);
}
