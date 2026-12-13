package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.jobs.entity.JobIngestionRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobIngestionRunRepository extends JpaRepository<JobIngestionRun, Long> {
    Optional<JobIngestionRun> findFirstByStatusOrderByFinishedAtDesc(String status);
    Optional<JobIngestionRun> findFirstByOrderByStartedAtDesc();
    List<JobIngestionRun> findTop20ByOrderByStartedAtDesc();
    boolean existsByStatus(String status);
}
