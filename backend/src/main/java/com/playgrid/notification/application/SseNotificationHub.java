package com.playgrid.notification.application;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * In-memory SSE push hub keyed strictly by authenticated recipient userId.
 * Clients reconnect with REST catchup (/api/v1/notifications).
 */
@Component
public class SseNotificationHub {
    private final Map<UUID, List<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();

    public SseEmitter register(UUID userId) {
        SseEmitter emitter = new SseEmitter(10 * 60 * 1000L);
        emittersByUser.compute(userId, (key, existing) -> {
            List<SseEmitter> active = existing == null ? new CopyOnWriteArrayList<>() : existing;
            while (active.size() >= 5) {
                SseEmitter oldest = active.remove(0);
                try { oldest.complete(); } catch (Exception ignored) {}
            }
            active.add(emitter);
            return active;
        });
        Runnable cleanup = () -> remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("status", "connected")));
        } catch (IOException | IllegalStateException e) {
            cleanup.run();
        }
        return emitter;
    }

    public boolean publish(UUID userId, String eventName, Object payload) {
        List<SseEmitter> list = emittersByUser.get(userId);
        if (list == null || list.isEmpty()) return false;
        boolean deliveredAny = false;
        for (SseEmitter em : list) {
            try {
                em.send(SseEmitter.event().name(eventName).data(payload));
                deliveredAny = true;
            } catch (IOException | IllegalStateException e) {
                remove(userId, em);
            }
        }
        return deliveredAny;
    }

    private void remove(UUID userId, SseEmitter emitter) {
        emittersByUser.computeIfPresent(userId, (key, active) -> {
            active.remove(emitter);
            return active.isEmpty() ? null : active;
        });
    }
}
