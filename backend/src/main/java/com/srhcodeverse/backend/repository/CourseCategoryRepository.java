package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.CourseCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CourseCategoryRepository extends JpaRepository<CourseCategory, Long> {
    List<CourseCategory> findAllByOrderByDisplayOrderAscNameAsc();
    Optional<CourseCategory> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
