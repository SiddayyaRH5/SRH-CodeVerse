package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Assessment;
import com.srhcodeverse.backend.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssessmentRepository extends JpaRepository<Assessment, Long> {
    List<Assessment> findByCourseOrderByCreatedAtDesc(Course course);
    Optional<Assessment> findByIdAndCourse(Long id, Course course);
    long countByCourse(Course course);
}
