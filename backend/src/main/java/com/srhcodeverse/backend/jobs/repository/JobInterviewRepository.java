package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.entity.JobApplication;
import com.srhcodeverse.backend.jobs.entity.JobInterview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobInterviewRepository extends JpaRepository<JobInterview, Long> {

    Optional<JobInterview> findByApplication(JobApplication application);

    Optional<JobInterview> findByIdAndApplication(Long id, JobApplication application);

    List<JobInterview> findByApplicationStudentOrderByScheduledAtDesc(User student);
}
