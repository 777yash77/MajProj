package com.playgrid.shared.audit;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {
    Page<AuditEvent> findByVenueIdOrderByCreatedAtDesc(UUID venueId, Pageable pageable);
    Page<AuditEvent> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, UUID entityId, Pageable pageable);
    Page<AuditEvent> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
