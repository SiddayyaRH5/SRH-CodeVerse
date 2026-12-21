package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    List<Company> findAllByOrderByNameAsc();
    Optional<Company> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
