package com.playgrid.shared.audit;

import com.playgrid.shared.util.JsonUtils;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
    private final AuditEventRepository repository;
    private final Clock clock;

    public AuditService(AuditEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public void record(UUID actorUserId, String action, String entityType, UUID entityId,
                       UUID venueId, UUID teamId, Map<String, Object> metadata) {
        AuditEvent evt = new AuditEvent(
                actorUserId, action, entityType, entityId, venueId, teamId,
                MDC.get("correlationId"),
                metadata == null ? "{}" : JsonUtils.toJson(metadata),
                clock.instant()
        );
        repository.save(evt);
    }

    public void record(UUID actorUserId, String action, String entityType, UUID entityId, Map<String, Object> metadata) {
        record(actorUserId, action, entityType, entityId, null, null, metadata);
    }
}
