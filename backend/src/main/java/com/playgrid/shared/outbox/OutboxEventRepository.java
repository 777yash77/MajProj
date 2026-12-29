package com.playgrid.shared.outbox;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    @Query("SELECT o FROM OutboxEvent o WHERE (o.status = 'PENDING' AND o.nextAttemptAt <= :now) " +
           "OR (o.status = 'PROCESSING' AND o.lockedUntil < :now) ORDER BY o.producedAt ASC")
    List<OutboxEvent> findDispatchable(@Param("now") Instant now, Pageable pageable);

    long countByStatus(String status);
}
