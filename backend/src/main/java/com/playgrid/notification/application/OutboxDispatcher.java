package com.playgrid.notification.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.playgrid.shared.outbox.OutboxEvent;
import com.playgrid.shared.outbox.OutboxEventRepository;
import com.playgrid.shared.util.JsonUtils;
import com.playgrid.venue.application.VenueAccessService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Durable DB-backed transactional outbox dispatcher.
 * Guarantees notifications are emitted ONLY after DB commit and survive backend restarts.
 */
@Service
public class OutboxDispatcher {
    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);

    private final OutboxEventRepository outboxRepo;
    private final NotificationService notificationService;
    private final VenueAccessService venueAccess;
    private final Clock clock;

    public OutboxDispatcher(OutboxEventRepository outboxRepo, NotificationService notificationService,
                            VenueAccessService venueAccess, Clock clock) {
        this.outboxRepo = outboxRepo;
        this.notificationService = notificationService;
        this.venueAccess = venueAccess;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${playgrid.outbox.poll-interval-ms:1000}")
    public void scheduledDrain() {
        try {
            drainBatch(50);
        } catch (Exception e) {
            log.debug("Outbox drain skipped/deferred: {}", e.getMessage());
        }
    }

    @Transactional
    public int drainBatch(int maxBatch) {
        Instant now = clock.instant();
        List<OutboxEvent> pending = outboxRepo.findDispatchable(now, PageRequest.of(0, maxBatch));
        int processed = 0;
        for (OutboxEvent evt : pending) {
            evt.markProcessing(now.plusSeconds(30));
            outboxRepo.save(evt);
            try {
                dispatchOne(evt);
                evt.markSent(clock.instant());
                outboxRepo.save(evt);
                processed++;
            } catch (Exception ex) {
                long backoffSec = Math.min(300, 1L << Math.min(evt.getAttempts(), 8));
                evt.markRetry(ex.getMessage(), clock.instant().plusSeconds(backoffSec));
                outboxRepo.save(evt);
            }
        }
        return processed;
    }

    private void dispatchOne(OutboxEvent evt) throws Exception {
        JsonNode node = JsonUtils.mapper().readTree(evt.getPayloadJson());
        switch (evt.getTopic()) {
            case "BOOKING_HOLD_CREATED" -> {
                UUID ownerId = UUID.fromString(node.get("ownerUserId").asText());
                UUID venueId = UUID.fromString(node.get("venueId").asText());
                notificationService.createAndDispatch(ownerId, "BOOKING", "INFO",
                        "New booking hold: " + node.get("bookingRef").asText(),
                        "A captain created a temporary booking hold awaiting payment reference/confirmation.",
                        "/owner", venueId, "BOOKING", evt.getAggregateId(), false, evt.getProducedAt(), evt.getId());
            }
            case "BOOKING_CONFIRMED" -> {
                UUID userId = UUID.fromString(node.get("bookedByUserId").asText());
                notificationService.createAndDispatch(userId, "BOOKING", "INFO",
                        "Booking confirmed: " + node.get("bookingRef").asText(),
                        "Venue confirmed your booking reservation.",
                        "/bookings", null, "BOOKING", evt.getAggregateId(), false, evt.getProducedAt(), evt.getId());
            }
            case "PAYMENT_ACKNOWLEDGED" -> {
                UUID payerId = UUID.fromString(node.get("payerUserId").asText());
                notificationService.createAndDispatch(payerId, "PAYMENT", "INFO",
                        "Direct payment acknowledged",
                        "Recipient manually acknowledged your direct transfer record (" + node.get("status").asText() + ").",
                        "/bookings", null, "PAYMENT_OBLIGATION", evt.getAggregateId(), false, evt.getProducedAt(), evt.getId());
            }
            case "CHALLENGE_MATCHED" -> {
                UUID awayCaptain = UUID.fromString(node.get("awayCaptainId").asText());
                long share = node.get("sharePaise").asLong();
                notificationService.createAndDispatch(awayCaptain, "CHALLENGE", "INFO",
                        "Challenge accepted by " + node.get("hostTeamName").asText(),
                        "Your direct team share is ₹" + (share / 100) + ". Pay the host captain directly outside PlayGrid and submit your reference.",
                        "/challenges", null, "CHALLENGE", evt.getAggregateId(), false, evt.getProducedAt(), evt.getId());
            }
            case "VENUEGUARD_INCIDENT", "VENUEGUARD_CAMERA_HEALTH" -> {
                UUID venueId = UUID.fromString(node.get("venueId").asText());
                String severity = node.path("severity").asText("REVIEW");
                String title = node.path("title").asText("VenueGuard alert");
                String body = node.path("body").asText("Review required in Safety Monitoring.");
                boolean simulated = node.path("simulated").asBoolean(false);
                // Strictly fan out ONLY to venue owner and venue staff explicitly granted security view/manage permissions!
                for (UUID recipientId : venueAccess.securityRecipientUserIds(venueId)) {
                    notificationService.createAndDispatch(recipientId,
                            "VENUEGUARD_INCIDENT".equals(evt.getTopic()) ? "SECURITY_ALERT" : "CAMERA_HEALTH",
                            severity, title, body,
                            "/owner/monitoring", venueId, evt.getAggregateType(), evt.getAggregateId(),
                            simulated, evt.getProducedAt(), evt.getId());
                }
            }
            default -> { /* No notification handler required for topic */ }
        }
    }
}
