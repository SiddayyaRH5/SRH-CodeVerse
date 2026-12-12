package com.srhcodeverse.backend.repository;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseLesson;
import com.srhcodeverse.backend.entity.CourseModule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface CourseLessonRepository extends JpaRepository<CourseLesson,Long>{
    List<CourseLesson> findByCourseOrderByModuleOrderAscLessonOrderAsc(Course course);
    Optional<CourseLesson> findByIdAndCourse(Long id, Course course);
    List<CourseLesson> findByModuleOrderByLessonOrderAsc(CourseModule module);
    long countByCourse(Course course);
    long countByModule(CourseModule module);
}
