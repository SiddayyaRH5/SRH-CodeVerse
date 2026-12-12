package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.jobs.entity.JobApplication;
import com.srhcodeverse.backend.jobs.entity.JobApplicationStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobApplicationStatusHistoryRepository extends JpaRepository<JobApplicationStatusHistory, Long> {

    List<JobApplicationStatusHistory> findByApplicationOrderByCreatedAtAsc(JobApplication application);
}
