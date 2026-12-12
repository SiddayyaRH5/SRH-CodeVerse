package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.entity.StudentCareerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudentCareerProfileRepository extends JpaRepository<StudentCareerProfile, Long> {

    Optional<StudentCareerProfile> findByUser(User user);
}
