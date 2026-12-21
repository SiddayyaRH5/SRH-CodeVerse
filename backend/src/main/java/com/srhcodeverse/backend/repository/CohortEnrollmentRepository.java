package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Cohort;
import com.srhcodeverse.backend.entity.CohortEnrollment;
import com.srhcodeverse.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CohortEnrollmentRepository extends JpaRepository<CohortEnrollment, Long> {
    List<CohortEnrollment> findByCohortOrderByEnrolledAtDesc(Cohort cohort);
    Optional<CohortEnrollment> findByCohortAndStudent(Cohort cohort, User student);
    boolean existsByCohortAndStudent(Cohort cohort, User student);
    long countByCohort(Cohort cohort);
}
