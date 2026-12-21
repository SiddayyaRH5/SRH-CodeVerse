package com.srhcodeverse.backend.repository;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
public interface CourseProgressRepository extends JpaRepository<CourseProgress,Long>{
    Optional<CourseProgress> findByUserAndCourse(User user, Course course);
    List<CourseProgress> findByUser(User user);
    List<CourseProgress> findByCourse(Course course);
    List<CourseProgress> findByCourseIn(Collection<Course> courses);
    long countByCourse(Course course);

    @Query("select count(distinct p.user.id) from CourseProgress p where p.course in :courses")
    long countDistinctStudentsByCourseIn(@Param("courses") Collection<Course> courses);

    @Query("select count(distinct p.user.id) from CourseProgress p")
    long countDistinctStudents();
}
