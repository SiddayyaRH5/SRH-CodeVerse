package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    Optional<JobPosting> findByIdAndStatus(Long id, JobStatus status);

    Page<JobPosting> findByStatus(JobStatus status, Pageable pageable);

    long countByStatus(JobStatus status);

    boolean existsByDedupeKey(String dedupeKey);

    Optional<JobPosting> findByDedupeKey(String dedupeKey);

    /**
     * Pessimistic read used by ingestion before mutating an existing posting. Locking
     * the row serializes the ingestion update with the expiry transition, so the
     * ingestion transaction observes a committed expiry (and never revives the job
     * from a stale PUBLISHED snapshot).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from JobPosting j where j.dedupeKey = :dedupeKey")
    Optional<JobPosting> findByDedupeKeyForUpdate(@Param("dedupeKey") String dedupeKey);

    List<JobPosting> findByStatusAndExpiresAtBefore(JobStatus status, LocalDateTime moment);

    /**
     * Narrow, conditional state transition for expiry. Only a row that is still in
     * {@code expectedStatus} is updated, and the returned count tells the caller
     * whether a concurrent writer already changed the row. Using a bulk update
     * (instead of saving a possibly stale entity) prevents an expiry result from
     * being overwritten and avoids clobbering unrelated columns.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update JobPosting j set j.status = :newStatus, j.lastVerifiedAt = :verifiedAt, "
            + "j.lastVerificationResult = :result, j.updatedAt = :verifiedAt "
            + "where j.id = :id and j.status = :expectedStatus")
    int applyVerification(@Param("id") Long id,
                          @Param("newStatus") JobStatus newStatus,
                          @Param("expectedStatus") JobStatus expectedStatus,
                          @Param("verifiedAt") LocalDateTime verifiedAt,
                          @Param("result") String result);

    long countByDiscoveredAtBetween(LocalDateTime from, LocalDateTime to);

    @Query("select j.sourceName, count(j) from JobPosting j where j.sourceName is not null group by j.sourceName")
    List<Object[]> countGroupedBySource();

    long countByStatusAndDiscoveredAtBetween(JobStatus status, LocalDateTime from, LocalDateTime to);

    @Query("""
            select j from JobPosting j
            where j.status = :status
              and (:experienceCategory is null or j.experienceCategory = :experienceCategory)
              and (:q = '' or lower(j.title) like lower(concat('%', :q, '%'))
                              or lower(j.companyName) like lower(concat('%', :q, '%'))
                              or lower(coalesce(j.requiredSkills, '')) like lower(concat('%', :q, '%')))
              and (:location = '' or lower(coalesce(j.location, '')) like lower(concat('%', :location, '%')))
              and (:employmentType is null or j.employmentType = :employmentType)
              and (:workArrangement is null or j.workArrangement = :workArrangement)
              and (:minExperience is null or j.requiredExperienceYears is null
                   or j.requiredExperienceYears <= :minExperience)
              and (:minSalary is null or j.salaryMax is null or j.salaryMax >= :minSalary)
              and (:gradYear = '' or coalesce(j.eligibleGraduationYears, '') = ''
                   or lower(j.eligibleGraduationYears) like lower(concat('%', :gradYear, '%')))
            """)
    Page<JobPosting> search(@Param("status") JobStatus status,
                            @Param("q") String q,
                            @Param("location") String location,
                            @Param("employmentType") EmploymentType employmentType,
                            @Param("workArrangement") WorkArrangement workArrangement,
                            @Param("minExperience") Integer minExperience,
                            @Param("minSalary") BigDecimal minSalary,
                            @Param("gradYear") String gradYear,
                            @Param("experienceCategory") String experienceCategory,
                            Pageable pageable);
}
