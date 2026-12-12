package com.srhcodeverse.backend.jobs.repository;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.entity.StudentResume;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentResumeRepository extends JpaRepository<StudentResume, Long> {

    List<StudentResume> findByStudentOrderByCreatedAtDesc(User student);

    Optional<StudentResume> findByIdAndStudent(Long id, User student);
}
