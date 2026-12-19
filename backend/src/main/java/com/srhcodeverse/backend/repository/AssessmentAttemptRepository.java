package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Assessment;
import com.srhcodeverse.backend.entity.AssessmentAttempt;
import com.srhcodeverse.backend.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, Long> {
    List<AssessmentAttempt> findByAssessmentAndStudentOrderByAttemptNumberDesc(Assessment assessment, User student);
    List<AssessmentAttempt> findByAssessmentOrderByStartedAtDesc(Assessment assessment);
    Optional<AssessmentAttempt> findByIdAndAssessmentAndStudent(Long id, Assessment assessment, User student);
    Optional<AssessmentAttempt> findByIdAndAssessment(Long id, Assessment assessment);
    Optional<AssessmentAttempt> findFirstByAssessmentAndStudentAndStatusOrderByAttemptNumberDesc(
            Assessment assessment, User student, AssessmentAttempt.Status status);
    long countByAssessmentAndStudent(Assessment assessment, User student);
    long countByAssessment(Assessment assessment);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AssessmentAttempt a where a.id = :id")
    Optional<AssessmentAttempt> findByIdForUpdate(@Param("id") Long id);
}
