package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.SecurityAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SecurityAuditEventRepository extends JpaRepository<SecurityAuditEvent, Long> {
    List<SecurityAuditEvent> findByActionOrderByCreatedAtDesc(String action);
}
