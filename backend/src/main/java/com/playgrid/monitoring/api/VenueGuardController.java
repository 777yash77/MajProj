package com.playgrid.monitoring.api;

import com.playgrid.monitoring.application.VenueGuardService;
import com.playgrid.monitoring.domain.MonitoringInterfaces;
import com.playgrid.shared.config.PlayGridProperties;
import com.playgrid.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class VenueGuardController {
    private final VenueGuardService service;
    private final PlayGridProperties properties;

    public VenueGuardController(VenueGuardService service, PlayGridProperties properties) {
        this.service = service;
        this.properties = properties;
    }

    @GetMapping("/owner/venues/{venueId}/monitoring/status")
    public Map<String, Object> status(@PathVariable UUID venueId) {
        var cameras = service.listCameras(CurrentUser.require().userId(), venueId);
        return Map.of(
                "venueId", venueId,
                "simulatorEnabled", properties.monitoring().simulatorEnabled(),
                "detectorCapabilityNote", "MVP includes simulated event replay and transparent temporal rules engine. No validated fight/theft ML model weights are bundled; non-simulated cameras truthfully report DETECTOR_UNAVAILABLE until an authorized edge detector is connected.",
                "cameras", cameras
        );
    }

    @GetMapping("/owner/venues/{venueId}/monitoring/cameras")
    public List<Map<String, Object>> cameras(@PathVariable UUID venueId) {
        return service.listCameras(CurrentUser.require().userId(), venueId);
    }

    @PostMapping("/owner/venues/{venueId}/monitoring/cameras")
    public ResponseEntity<Map<String, Object>> addCamera(@PathVariable UUID venueId, @Valid @RequestBody CreateCameraRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.registerCamera(
                CurrentUser.require().userId(), venueId, req.resourceId(),
                req.areaLabel(), req.alias(), req.sourceType(), Boolean.TRUE.equals(req.simulated())));
    }

    @PostMapping("/owner/venues/{venueId}/monitoring/cameras/{cameraId}/pause")
    public Map<String, Object> pause(@PathVariable UUID venueId, @PathVariable UUID cameraId, @RequestBody PauseRequest req) {
        return service.toggleCameraPause(CurrentUser.require().userId(), venueId, cameraId, req.paused());
    }

    @GetMapping("/owner/venues/{venueId}/monitoring/zones")
    public List<Map<String, Object>> zones(@PathVariable UUID venueId) {
        return service.listZones(CurrentUser.require().userId(), venueId);
    }

    @PostMapping("/owner/venues/{venueId}/monitoring/zones")
    public ResponseEntity<Map<String, Object>> addZone(@PathVariable UUID venueId, @Valid @RequestBody CreateZoneRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createZone(
                CurrentUser.require().userId(), venueId, req.cameraId(), req.name(),
                req.zoneType(), req.polygonJson(), req.restrictedScheduleJson()));
    }

    @GetMapping("/owner/venues/{venueId}/monitoring/rules")
    public List<Map<String, Object>> rules(@PathVariable UUID venueId) {
        return service.listRules(CurrentUser.require().userId(), venueId);
    }

    @PutMapping("/owner/venues/{venueId}/monitoring/rules")
    public Map<String, Object> upsertRule(@PathVariable UUID venueId, @Valid @RequestBody RuleRequest req) {
        return service.upsertRule(CurrentUser.require().userId(), venueId, req.cameraId(), req.zoneId(),
                req.eventType(), req.enabled(), req.minConfidence(), req.persistenceSeconds(),
                req.cooldownSeconds(), req.severity(), req.scheduleMode());
    }

    @PostMapping("/owner/venues/{venueId}/monitoring/agents")
    public ResponseEntity<Map<String, Object>> issueAgent(@PathVariable UUID venueId, @Valid @RequestBody IssueAgentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.issueAgentToken(
                CurrentUser.require().userId(), venueId, req.cameraId(), req.label()));
    }

    @DeleteMapping("/owner/venues/{venueId}/monitoring/agents/{agentId}")
    public Map<String, Object> revokeAgent(@PathVariable UUID venueId, @PathVariable UUID agentId) {
        return service.revokeAgent(CurrentUser.require().userId(), venueId, agentId);
    }

    @GetMapping("/owner/venues/{venueId}/monitoring/incidents")
    public List<Map<String, Object>> incidents(@PathVariable UUID venueId,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String eventType) {
        return service.listIncidents(CurrentUser.require().userId(), venueId, status, eventType);
    }

    @GetMapping("/owner/venues/{venueId}/monitoring/incidents/{incidentId}")
    public Map<String, Object> incidentDetail(@PathVariable UUID venueId, @PathVariable UUID incidentId) {
        return service.incidentDetail(CurrentUser.require().userId(), venueId, incidentId);
    }

    @PostMapping("/owner/venues/{venueId}/monitoring/incidents/{incidentId}/acknowledge")
    public Map<String, Object> ack(@PathVariable UUID venueId, @PathVariable UUID incidentId, @RequestBody(required = false) NoteRequest req) {
        return service.transitionIncident(CurrentUser.require().userId(), venueId, incidentId, "ACKNOWLEDGED", null, req != null ? req.note() : null);
    }

    @PostMapping("/owner/venues/{venueId}/monitoring/incidents/{incidentId}/resolve")
    public Map<String, Object> resolve(@PathVariable UUID venueId, @PathVariable UUID incidentId, @Valid @RequestBody ResolveRequest req) {
        return service.transitionIncident(CurrentUser.require().userId(), venueId, incidentId, "RESOLVED", req.resolution(), req.note());
    }

    @PostMapping("/owner/venues/{venueId}/monitoring/evidence/{evidenceId}/link")
    public Map<String, Object> evidenceLink(@PathVariable UUID venueId, @PathVariable UUID evidenceId, @RequestBody(required = false) NoteRequest req) {
        return service.requestEvidenceLink(CurrentUser.require().userId(), venueId, evidenceId, req != null ? req.note() : "Owner incident review");
    }

    /** Short-lived HMAC-signed private evidence streaming endpoint. */
    @GetMapping("/monitoring/evidence/signed/{evidenceId}")
    public ResponseEntity<byte[]> signedEvidence(@PathVariable UUID evidenceId, @RequestParam long exp, @RequestParam String sig) {
        var blob = service.fetchSignedEvidence(evidenceId, exp, sig);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(blob.contentType()))
                .header("Cache-Control", "no-store, private")
                .header("X-Content-Type-Options", "nosniff")
                .body(blob.bytes());
    }

    /** Dev-only synthetic event replay endpoint (disabled in prod profile). */
    @PostMapping("/owner/venues/{venueId}/monitoring/simulate/event")
    public Map<String, Object> simulateEvent(@PathVariable UUID venueId, @Valid @RequestBody SimEventRequest req) {
        return service.simulateObservation(CurrentUser.require().userId(), venueId, new MonitoringInterfaces.IngestEventPayload(
                req.externalEventId(), req.cameraId(), req.zoneId(), req.eventType(),
                req.observedAt() != null ? Instant.parse(req.observedAt()) : null,
                req.durationSeconds(), req.confidence(), req.suggestedSeverity(),
                "SIMULATOR_v1", null, req.reason(),
                req.duringClosedHours(), req.authorizedAccess(), true, req.includeSampleEvidence()
        ));
    }

    @PostMapping("/owner/venues/{venueId}/monitoring/simulate/heartbeat")
    public Map<String, Object> simulateHeartbeat(@PathVariable UUID venueId, @Valid @RequestBody HeartbeatRequest req) {
        return service.simulateHeartbeat(CurrentUser.require().userId(), venueId, req.cameraId(), req.detectorStatus());
    }

    /** Edge agent ingestion endpoints (authenticated with rotating scoped X-Agent-Token). */
    @PostMapping("/monitoring/agents/events")
    public Map<String, Object> agentEvent(@RequestHeader(value = "X-Agent-Token", required = false) String token,
                                          @Valid @RequestBody SimEventRequest req) {
        return service.ingestFromAgent(token, new MonitoringInterfaces.IngestEventPayload(
                req.externalEventId(), req.cameraId(), req.zoneId(), req.eventType(),
                req.observedAt() != null ? Instant.parse(req.observedAt()) : null,
                req.durationSeconds(), req.confidence(), req.suggestedSeverity(),
                req.modelVersion(), req.configRevision(), req.reason(),
                req.duringClosedHours(), req.authorizedAccess(), req.simulated(), req.includeSampleEvidence()
        ));
    }

    @PostMapping("/monitoring/agents/heartbeat")
    public Map<String, Object> agentHeartbeat(@RequestHeader(value = "X-Agent-Token", required = false) String token,
                                              @Valid @RequestBody HeartbeatRequest req) {
        return service.recordHeartbeat(token, req.cameraId(), req.detectorStatus());
    }

    public record CreateCameraRequest(UUID resourceId, @NotBlank String areaLabel, @NotBlank String alias, String sourceType, Boolean simulated) {}
    public record PauseRequest(boolean paused) {}
    public record CreateZoneRequest(@NotNull UUID cameraId, @NotBlank String name, @NotBlank String zoneType, @NotBlank String polygonJson, String restrictedScheduleJson) {}
    public record RuleRequest(@NotNull UUID cameraId, UUID zoneId, @NotBlank String eventType, boolean enabled, double minConfidence, int persistenceSeconds, int cooldownSeconds, @NotBlank String severity, @NotBlank String scheduleMode) {}
    public record IssueAgentRequest(UUID cameraId, @NotBlank String label) {}
    public record NoteRequest(String note) {}
    public record ResolveRequest(@NotBlank String resolution, String note) {}
    public record HeartbeatRequest(@NotNull UUID cameraId, String detectorStatus) {}
    public record SimEventRequest(@NotBlank String externalEventId, @NotNull UUID cameraId, UUID zoneId, @NotBlank String eventType,
                                  String observedAt, int durationSeconds, Double confidence, String suggestedSeverity,
                                  String modelVersion, Integer configRevision, String reason,
                                  boolean duringClosedHours, boolean authorizedAccess, boolean simulated, boolean includeSampleEvidence) {}
}
