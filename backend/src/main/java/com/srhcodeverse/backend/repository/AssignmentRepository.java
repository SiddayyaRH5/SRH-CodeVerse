package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Assignment;
import com.srhcodeverse.backend.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    List<Assignment> findByCourseOrderByCreatedAtDesc(Course course);
    List<Assignment> findByCourseAndStatusOrderByDueAtAsc(Course course, Assignment.Status status);
    Optional<Assignment> findByIdAndCourse(Long id, Course course);
    long countByCourse(Course course);
    long countByCourseAndStatus(Course course, Assignment.Status status);
}
