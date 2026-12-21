package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.SecurityAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SecurityAuditEventRepository extends JpaRepository<SecurityAuditEvent, Long> {
    List<SecurityAuditEvent> findByActionOrderByCreatedAtDesc(String action);
    List<SecurityAuditEvent> findTop15ByOrderByCreatedAtDesc();

    @Query("""
            select e from SecurityAuditEvent e
            where (:action = '' or lower(e.action) = lower(:action))
              and (:q = '' or lower(e.action) like lower(concat('%', :q, '%'))
                           or lower(coalesce(e.actor, '')) like lower(concat('%', :q, '%'))
                           or lower(coalesce(e.target, '')) like lower(concat('%', :q, '%'))
                           or lower(coalesce(e.details, '')) like lower(concat('%', :q, '%')))
            order by e.createdAt desc
            """)
    Page<SecurityAuditEvent> search(@Param("action") String action,
                                    @Param("q") String q,
                                    Pageable pageable);
}
