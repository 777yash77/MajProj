package com.playgrid.shared.util;

import com.playgrid.notification.application.SseNotificationHub;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Deliver invalidations only after commit. Clients must re-authorize when fetching the data. */
@Service
public class LiveUpdates {
    private final SseNotificationHub hub;

    public LiveUpdates(SseNotificationHub hub) { this.hub = hub; }

    public void changed(Collection<UUID> recipients, String topic) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                recipients.stream().distinct().forEach(id -> hub.publish(id, "update", Map.of("topic", topic)));
            }
        });
    }
}
