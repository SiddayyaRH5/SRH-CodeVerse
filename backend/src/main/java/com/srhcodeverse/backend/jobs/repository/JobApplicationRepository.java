package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.entity.ApplicationStatus;
import com.srhcodeverse.backend.jobs.entity.JobApplication;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    boolean existsByJobAndStudent(JobPosting job, User student);

    long countByJob(JobPosting job);

    long countByStudent(User student);

    long countByStudentAndStatus(User student, ApplicationStatus status);

    List<JobApplication> findByStudentOrderByCreatedAtDesc(User student);

    List<JobApplication> findTop10ByStudentOrderByUpdatedAtDesc(User student);

    Optional<JobApplication> findByIdAndStudent(Long id, User student);

    Optional<JobApplication> findByIdAndJob(Long id, JobPosting job);

    Page<JobApplication> findByJob(JobPosting job, Pageable pageable);

    Page<JobApplication> findByJobAndStatus(JobPosting job, ApplicationStatus status, Pageable pageable);

    @Query("""
            select a from JobApplication a
            where a.job.id = :jobId
              and (:status is null or a.status = :status)
              and (:q = '' or lower(a.student.username) like lower(concat('%', :q, '%'))
                              or lower(a.student.email) like lower(concat('%', :q, '%')))
            """)
    Page<JobApplication> searchByJob(@Param("jobId") Long jobId,
                                     @Param("status") ApplicationStatus status,
                                     @Param("q") String q,
                                     Pageable pageable);

    @Query("""
            select a from JobApplication a
            where a.job.id = :jobId
              and (:status is null or a.status = :status)
            order by a.createdAt asc
            """)
    List<JobApplication> exportByJob(@Param("jobId") Long jobId,
                                     @Param("status") ApplicationStatus status);
}
