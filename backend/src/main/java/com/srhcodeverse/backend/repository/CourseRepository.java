package com.srhcodeverse.backend.repository;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface CourseRepository extends JpaRepository<Course,Long>{
    Optional<Course> findBySlug(String slug);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from Course c where c.slug = :slug")
    Optional<Course> findBySlugForUpdate(@org.springframework.data.repository.query.Param("slug") String slug);

    List<Course> findByOwnerOrderByIdAsc(User owner);
    List<Course> findAllByOrderByIdAsc();
}
