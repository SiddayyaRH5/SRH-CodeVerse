package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.AssignmentGradeRecord;
import com.srhcodeverse.backend.entity.AssignmentSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssignmentGradeRecordRepository extends JpaRepository<AssignmentGradeRecord, Long> {
    List<AssignmentGradeRecord> findBySubmissionOrderByGradedAtDesc(AssignmentSubmission submission);
}
