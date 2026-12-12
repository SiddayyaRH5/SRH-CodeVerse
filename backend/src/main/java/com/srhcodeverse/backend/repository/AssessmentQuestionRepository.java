package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Assessment;
import com.srhcodeverse.backend.entity.AssessmentQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssessmentQuestionRepository extends JpaRepository<AssessmentQuestion, Long> {
    List<AssessmentQuestion> findByAssessmentOrderByDisplayOrderAsc(Assessment assessment);
    Optional<AssessmentQuestion> findByIdAndAssessment(Long id, Assessment assessment);
    long countByAssessment(Assessment assessment);
}
