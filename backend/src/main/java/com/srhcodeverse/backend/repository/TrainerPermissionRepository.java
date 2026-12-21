package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.TrainerPermission;
import com.srhcodeverse.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TrainerPermissionRepository extends JpaRepository<TrainerPermission, Long> {
    Optional<TrainerPermission> findByUser(User user);
    Optional<TrainerPermission> findByUserId(Long userId);
}
