package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.entity.SecurityAuditEvent;
import com.srhcodeverse.backend.repository.SecurityAuditEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists privileged admin and trainer actions into the existing
 * {@code security_audit_events} table. Never pass passwords, tokens or secrets.
 */
@Service
public class AuditLogService {

    private final SecurityAuditEventRepository repository;

    public AuditLogService(SecurityAuditEventRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void record(String action, String actor, String target, String details) {
        String safeAction = truncate(action == null ? "UNKNOWN" : action.trim().toUpperCase(), 64);
        String safeActor = truncate(actor, 320);
        String safeTarget = truncate(target, 320);
        String safeDetails = truncate(details, 2000);
        repository.save(SecurityAuditEvent.builder()
                .action(safeAction)
                .actor(safeActor)
                .target(safeTarget)
                .details(safeDetails)
                .build());
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}
