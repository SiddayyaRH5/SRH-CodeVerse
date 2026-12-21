package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.TrainerInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TrainerInvitationRepository extends JpaRepository<TrainerInvitation, Long> {
    List<TrainerInvitation> findAllByOrderByCreatedAtDesc();
    Optional<TrainerInvitation> findByTokenHash(String tokenHash);
    List<TrainerInvitation> findByEmailIgnoreCaseAndStatus(String email, String status);
    boolean existsByEmailIgnoreCaseAndStatus(String email, String status);
}
