package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Cohort;
import com.srhcodeverse.backend.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CohortRepository extends JpaRepository<Cohort, Long> {
    List<Cohort> findByCourseOrderByCreatedAtDesc(Course course);
    Optional<Cohort> findByIdAndCourse(Long id, Course course);
    boolean existsByCourseAndCode(Course course, String code);
    long countByCourseIn(List<Course> courses);
}
