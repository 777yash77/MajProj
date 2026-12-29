package com.playgrid.shared.outbox;

import com.playgrid.shared.util.JsonUtils;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class OutboxService {
    private final OutboxEventRepository repository;
    private final Clock clock;

    public OutboxService(OutboxEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public OutboxEvent enqueue(String topic, String aggregateType, UUID aggregateId, Object payload) {
        OutboxEvent event = new OutboxEvent(topic, aggregateType, aggregateId, JsonUtils.toJson(payload), clock.instant());
        return repository.save(event);
    }
}
