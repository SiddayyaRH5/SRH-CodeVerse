package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.TrainerApplication;
import com.srhcodeverse.backend.entity.TrainerApplicationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrainerApplicationRepository extends JpaRepository<TrainerApplication, Long> {

    List<TrainerApplication> findAllByOrderByCreatedAtDesc();

    List<TrainerApplication> findByStatusOrderByCreatedAtAsc(TrainerApplicationStatus status);

    boolean existsByUsernameAndStatus(String username, TrainerApplicationStatus status);

    boolean existsByEmailIgnoreCaseAndStatus(String email, TrainerApplicationStatus status);
}
