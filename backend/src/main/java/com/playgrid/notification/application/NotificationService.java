package com.playgrid.notification.application;

import com.playgrid.shared.config.PlayGridProperties;
import com.playgrid.shared.db.SqlUuid;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final JdbcTemplate jdbc;
    private final SseNotificationHub sseHub;
    private final PlayGridProperties properties;
    private final Clock clock;

    public NotificationService(JdbcTemplate jdbc, SseNotificationHub sseHub, PlayGridProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.sseHub = sseHub;
        this.properties = properties;
        this.clock = clock;
    }

    /** Creates a persistent inbox notification, pushes via SSE if connected, and records latency in alert_deliveries. */
    public UUID createAndDispatch(UUID recipientUserId, String category, String severity, String title, String body,
                                  String actionLink, UUID venueId, String refType, UUID refId, boolean simulated,
                                  Instant producedAt, UUID outboxEventId) {
        UUID notifId = UUID.randomUUID();
        Instant now = clock.instant();
        Instant prod = producedAt != null ? producedAt : now;
        jdbc.update(
                "INSERT INTO notifications (id, recipient_user_id, category, severity, title, body, action_link, venue_id, reference_type, reference_id, simulated, produced_at, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                notifId, recipientUserId, category, severity, title, body, actionLink, venueId,
                refType, refId, simulated, java.sql.Timestamp.from(prod), java.sql.Timestamp.from(now)
        );
        Map<String, Object> ssePayload = Map.of(
                "id", notifId.toString(),
                "category", category,
                "severity", severity,
                "title", title,
                "body", body,
                "simulated", simulated,
                "producedAt", prod.toString(),
                "actionLink", actionLink == null ? "" : actionLink
        );
        boolean pushed = sseHub.publish(recipientUserId, "notification", ssePayload);
        Instant deliveredAt = clock.instant();
        long latencyMs = Math.max(0L, Duration.between(prod, deliveredAt).toMillis());
        jdbc.update(
                "INSERT INTO alert_deliveries (id, outbox_event_id, notification_id, venue_id, channel, recipient_user_id, status, produced_at, delivered_at, latency_ms, attempt_number, created_at) " +
                "VALUES (?, ?, ?, ?, 'IN_APP_SSE', ?, ?, ?, ?, ?, 1, ?)",
                UUID.randomUUID(), outboxEventId, notifId, venueId, recipientUserId,
                pushed ? "DELIVERED" : "STORED_FOR_CATCHUP",
                java.sql.Timestamp.from(prod), java.sql.Timestamp.from(deliveredAt), latencyMs, java.sql.Timestamp.from(deliveredAt)
        );
        if (properties.notifications().fcmEnabled()) {
            // Config-gated optional FCM adapter stub — never claims background push works without credentials.
            log.debug("FCM adapter enabled (project={}) — payload omits sensitive footage/identity", properties.notifications().fcmProjectId());
            jdbc.update(
                    "INSERT INTO alert_deliveries (id, outbox_event_id, notification_id, venue_id, channel, recipient_user_id, status, produced_at, delivered_at, latency_ms, attempt_number, error_message, created_at) " +
                    "VALUES (?, ?, ?, ?, 'FCM_OPTIONAL', ?, 'SKIPPED_DISABLED', ?, NULL, NULL, 1, 'No live FCM credentials configured in MVP', ?)",
                    UUID.randomUUID(), outboxEventId, notifId, venueId, recipientUserId,
                    java.sql.Timestamp.from(prod), java.sql.Timestamp.from(deliveredAt)
            );
        }
        return notifId;
    }

    public List<Map<String, Object>> inboxForUser(UUID userId, boolean unreadOnly, int limit) {
        String sql = "SELECT id, category, severity, title, body, action_link, venue_id, reference_type, reference_id, simulated, read_at, produced_at, created_at " +
                "FROM notifications WHERE recipient_user_id = ? " + (unreadOnly ? "AND read_at IS NULL " : "") +
                "ORDER BY created_at DESC LIMIT ?";
        return jdbc.query(sql, (rs, i) -> Map.<String, Object>ofEntries(
                Map.entry("id", SqlUuid.get(rs, "id")),
                Map.entry("category", rs.getString("category")),
                Map.entry("severity", rs.getString("severity")),
                Map.entry("title", rs.getString("title")),
                Map.entry("body", rs.getString("body")),
                Map.entry("actionLink", rs.getString("action_link") == null ? "" : rs.getString("action_link")),
                Map.entry("venueId", SqlUuid.get(rs, "venue_id") == null ? "" : SqlUuid.get(rs, "venue_id").toString()),
                Map.entry("simulated", rs.getBoolean("simulated")),
                Map.entry("read", rs.getTimestamp("read_at") != null),
                Map.entry("producedAt", rs.getTimestamp("produced_at").toInstant().toString()),
                Map.entry("createdAt", rs.getTimestamp("created_at").toInstant().toString())
        ), userId, Math.min(limit, 100));
    }

    public int markRead(UUID userId, UUID notificationId) {
        return jdbc.update("UPDATE notifications SET read_at = ? WHERE id = ? AND recipient_user_id = ? AND read_at IS NULL",
                java.sql.Timestamp.from(clock.instant()), notificationId, userId);
    }

    public int markAllRead(UUID userId) {
        return jdbc.update("UPDATE notifications SET read_at = ? WHERE recipient_user_id = ? AND read_at IS NULL",
                java.sql.Timestamp.from(clock.instant()), userId);
    }
}
