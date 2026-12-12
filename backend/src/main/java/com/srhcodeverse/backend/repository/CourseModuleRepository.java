package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseModule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CourseModuleRepository extends JpaRepository<CourseModule, Long> {
    List<CourseModule> findByCourseOrderByModuleOrderAsc(Course course);
    Optional<CourseModule> findByIdAndCourse(Long id, Course course);
    long countByCourse(Course course);
}
