package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.SavedJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavedJobRepository extends JpaRepository<SavedJob, Long> {

    List<SavedJob> findByStudentOrderByCreatedAtDesc(User student);

    boolean existsByStudentAndJob(User student, JobPosting job);

    Optional<SavedJob> findByStudentAndJob(User student, JobPosting job);
}
