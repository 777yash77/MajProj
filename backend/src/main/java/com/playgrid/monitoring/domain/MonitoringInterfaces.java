package com.playgrid.monitoring.domain;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Typed architecture interfaces for PlayGrid VenueGuard (section 13.1). */
public final class MonitoringInterfaces {
    private MonitoringInterfaces() {}

    public interface CameraRegistry {
        Map<String, Object> registerCamera(UUID actorId, UUID venueId, UUID resourceId, String areaLabel,
                                           String alias, String sourceType, boolean simulated);
        List<Map<String, Object>> listCameras(UUID actorId, UUID venueId);
    }

    public interface DetectionEventIngest {
        Map<String, Object> ingestFromAgent(String rawAgentToken, IngestEventPayload payload);
    }

    public interface IncidentService {
        Map<String, Object> transitionIncident(UUID actorId, UUID venueId, UUID incidentId,
                                               String targetStatus, String resolution, String note);
    }

    public interface AlertDispatcher {
        void enqueueIncidentAlert(UUID venueId, UUID incidentId, String severity,
                                  String title, String body, boolean simulated, Instant producedAt);
    }

    public interface EvidenceStorage {
        UUID storeSyntheticEvidence(UUID venueId, UUID cameraId, String label, String eventType);
        String createSignedAccessPath(UUID evidenceId, UUID venueId);
    }

    public interface DetectorAdapter {
        String adapterId();
        boolean isAvailable();
        String statusReason();
        List<String> capabilities();
    }

    public record IngestEventPayload(
            String externalEventId,
            UUID cameraId,
            UUID zoneId,
            String eventType,
            Instant observedAt,
            int durationSeconds,
            Double confidence,
            String suggestedSeverity,
            String modelVersion,
            Integer configRevision,
            String reason,
            boolean duringClosedHours,
            boolean authorizedAccess,
            boolean simulated,
            boolean includeSampleEvidence
    ) {}
}
