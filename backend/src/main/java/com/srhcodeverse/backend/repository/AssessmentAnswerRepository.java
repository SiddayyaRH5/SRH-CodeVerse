package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.AssessmentAnswer;
import com.srhcodeverse.backend.entity.AssessmentAttempt;
import com.srhcodeverse.backend.entity.AssessmentQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssessmentAnswerRepository extends JpaRepository<AssessmentAnswer, Long> {
    List<AssessmentAnswer> findByAttempt(AssessmentAttempt attempt);
    Optional<AssessmentAnswer> findByAttemptAndQuestion(AssessmentAttempt attempt, AssessmentQuestion question);
}
