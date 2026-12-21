package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseTrainerAssignment;
import com.srhcodeverse.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CourseTrainerAssignmentRepository extends JpaRepository<CourseTrainerAssignment, Long> {
    List<CourseTrainerAssignment> findByCourseOrderByAssignedAtAsc(Course course);
    List<CourseTrainerAssignment> findByTrainerOrderByAssignedAtDesc(User trainer);
    Optional<CourseTrainerAssignment> findByCourseAndTrainer(Course course, User trainer);
    boolean existsByCourseAndTrainer(Course course, User trainer);
    long countByTrainer(User trainer);

    @Query("select a.course from CourseTrainerAssignment a where a.trainer = :trainer")
    List<Course> findCoursesByTrainer(@Param("trainer") User trainer);
}
