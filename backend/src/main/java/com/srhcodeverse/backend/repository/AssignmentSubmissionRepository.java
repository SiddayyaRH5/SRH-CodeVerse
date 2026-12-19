package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Assignment;
import com.srhcodeverse.backend.entity.AssignmentSubmission;
import com.srhcodeverse.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, Long> {
    List<AssignmentSubmission> findByAssignmentOrderBySubmittedAtDesc(Assignment assignment);
    List<AssignmentSubmission> findByAssignmentAndStudentOrderByAttemptNumberDesc(Assignment assignment, User student);
    Optional<AssignmentSubmission> findByIdAndAssignment(Long id, Assignment assignment);
    Optional<AssignmentSubmission> findFirstByAssignmentAndStudentOrderByAttemptNumberDesc(Assignment assignment, User student);
    long countByAssignmentAndStudent(Assignment assignment, User student);
    long countByAssignment(Assignment assignment);
    long countByAssignmentAndStatus(Assignment assignment, AssignmentSubmission.Status status);
}
