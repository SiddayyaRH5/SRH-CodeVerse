package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Problem;
import com.srhcodeverse.backend.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProblemRepository extends JpaRepository<Problem, Long> {
	long countByDifficulty(Problem.Difficulty difficulty);
	long countByCreatedBy(User createdBy);
	List<Problem> findByCreatedBy(User createdBy);
}