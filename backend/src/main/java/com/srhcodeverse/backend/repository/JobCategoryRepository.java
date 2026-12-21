package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.JobCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobCategoryRepository extends JpaRepository<JobCategory, Long> {
    List<JobCategory> findAllByOrderByNameAsc();
    Optional<JobCategory> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
