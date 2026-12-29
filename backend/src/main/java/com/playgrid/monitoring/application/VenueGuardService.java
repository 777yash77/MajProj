package com.playgrid.monitoring.application;

import com.playgrid.monitoring.domain.MonitoringInterfaces;
import com.playgrid.monitoring.domain.TemporalRulesEngine;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.config.PlayGridProperties;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.outbox.OutboxService;
import com.playgrid.shared.storage.StorageService;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.shared.util.JsonUtils;
import com.playgrid.venue.application.VenueAccessService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VenueGuardService implements
        MonitoringInterfaces.CameraRegistry,
        MonitoringInterfaces.DetectionEventIngest,
        MonitoringInterfaces.IncidentService,
        MonitoringInterfaces.AlertDispatcher,
        MonitoringInterfaces.EvidenceStorage {

    private static final Map<String, Set<String>> INCIDENT_TRANSITIONS = Map.of(
            "NEW", Set.of("ACKNOWLEDGED", "UNDER_REVIEW", "RESOLVED"),
            "ACKNOWLEDGED", Set.of("UNDER_REVIEW", "RESOLVED"),
            "UNDER_REVIEW", Set.of("RESOLVED"),
            "RESOLVED", Set.of("UNDER_REVIEW") // Explicit recorded reopen only
    );
    private static final Set<String> VALID_RESOLUTIONS = Set.of("BENIGN", "CONFIRMED_BY_HUMAN", "UNDETERMINED", "FALSE_POSITIVE");

    private final JdbcTemplate jdbc;
    private final VenueAccessService venueAccess;
    private final StorageService storage;
    private final OutboxService outbox;
    private final AuditService audit;
    private final PlayGridProperties properties;
    private final Clock clock;

    public VenueGuardService(JdbcTemplate jdbc, VenueAccessService venueAccess, StorageService storage,
                             OutboxService outbox, AuditService audit, PlayGridProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.venueAccess = venueAccess;
        this.storage = storage;
        this.outbox = outbox;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Map<String, Object> registerCamera(UUID actorId, UUID venueId, UUID resourceId, String areaLabel,
                                              String alias, String sourceType, boolean simulated) {
        venueAccess.requireSecurityManager(venueId, actorId);
        String src = sourceType == null ? "SIMULATOR" : sourceType.toUpperCase();
        if (!Set.of("SIMULATOR", "FILE", "RTSP").contains(src)) {
            throw ApiException.badRequest("INVALID_SOURCE_TYPE", "sourceType must be SIMULATOR, FILE, or RTSP");
        }
        boolean isSim = "SIMULATOR".equals(src) || simulated;
        String initialStatus = isSim ? "DEMO" : "DETECTOR_UNAVAILABLE";
        String caps = isSim
                ? "[\"SIMULATED_ALTERCATION\",\"SIMULATED_RESTRICTED_ZONE\",\"SIMULATED_EQUIPMENT\",\"SIMULATED_HEALTH\"]"
                : "[]";
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        // NOTE: RTSP URLs/credentials are NEVER accepted via public API or stored in plaintext here.
        jdbc.update(
                "INSERT INTO cameras (id, venue_id, resource_id, area_label, alias, source_type, enabled, paused, simulated, detector_status, capabilities_json, config_revision, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, TRUE, FALSE, ?, ?, ?, 1, ?, ?)",
                id, venueId, resourceId, areaLabel.trim(), alias.trim(), src, isSim, initialStatus, caps,
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        audit.record(actorId, "CAMERA_REGISTERED", "CAMERA", id, venueId, null,
                Map.of("alias", alias, "sourceType", src, "simulated", isSim));
        return Map.of("id", id, "venueId", venueId, "areaLabel", areaLabel, "alias", alias,
                "sourceType", src, "simulated", isSim, "detectorStatus", initialStatus);
    }

    @Override
    public List<Map<String, Object>> listCameras(UUID actorId, UUID venueId) {
        venueAccess.requireSecurityViewer(venueId, actorId);
        return jdbc.query(
                "SELECT id, venue_id, resource_id, area_label, alias, source_type, enabled, paused, simulated, detector_status, capabilities_json, config_revision, last_heartbeat_at FROM cameras WHERE venue_id = ? ORDER BY created_at",
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("venueId", SqlUuid.get(rs, "venue_id")),
                        Map.entry("areaLabel", rs.getString("area_label")),
                        Map.entry("alias", rs.getString("alias")),
                        Map.entry("sourceType", rs.getString("source_type")),
                        Map.entry("enabled", rs.getBoolean("enabled")),
                        Map.entry("paused", rs.getBoolean("paused")),
                        Map.entry("simulated", rs.getBoolean("simulated")),
                        Map.entry("detectorStatus", rs.getString("detector_status")),
                        Map.entry("capabilitiesJson", rs.getString("capabilities_json")),
                        Map.entry("configRevision", rs.getInt("config_revision")),
                        Map.entry("lastHeartbeatAt", rs.getTimestamp("last_heartbeat_at") != null ? rs.getTimestamp("last_heartbeat_at").toInstant().toString() : "")
                ),
                venueId
        );
    }

    @Transactional
    public Map<String, Object> toggleCameraPause(UUID actorId, UUID venueId, UUID cameraId, boolean paused) {
        venueAccess.requireSecurityManager(venueId, actorId);
        String nextStatus = paused ? "PAUSED" : "DEMO";
        int updated = jdbc.update("UPDATE cameras SET paused = ?, detector_status = CASE WHEN simulated THEN ? ELSE CASE WHEN ? THEN 'PAUSED' ELSE 'DETECTOR_UNAVAILABLE' END END, updated_at = ? WHERE id = ? AND venue_id = ?",
                paused, nextStatus, paused, java.sql.Timestamp.from(clock.instant()), cameraId, venueId);
        if (updated == 0) throw ApiException.notFound("CAMERA_NOT_FOUND", "Camera not found in this venue");
        audit.record(actorId, paused ? "CAMERA_PAUSED" : "CAMERA_RESUMED", "CAMERA", cameraId, venueId, null, Map.of());
        return Map.of("cameraId", cameraId, "paused", paused);
    }

    @Transactional
    public Map<String, Object> createZone(UUID actorId, UUID venueId, UUID cameraId, String name,
                                          String zoneType, String polygonJson, String restrictedScheduleJson) {
        venueAccess.requireSecurityManager(venueId, actorId);
        TemporalRulesEngine.validateNormalizedPolygon(polygonJson);
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM cameras WHERE id = ? AND venue_id = ?", Integer.class, cameraId, venueId);
        if (exists == null || exists == 0) throw ApiException.notFound("CAMERA_NOT_FOUND", "Camera not found");
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        jdbc.update(
                "INSERT INTO monitoring_zones (id, camera_id, venue_id, name, zone_type, polygon_json, restricted_schedule_json, enabled, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, TRUE, ?, ?)",
                id, cameraId, venueId, name.trim(), zoneType.toUpperCase(), polygonJson,
                restrictedScheduleJson != null ? restrictedScheduleJson : "{\"mode\":\"AFTER_HOURS\"}",
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        jdbc.update("UPDATE cameras SET config_revision = config_revision + 1 WHERE id = ?", cameraId);
        audit.record(actorId, "MONITORING_ZONE_CREATED", "MONITORING_ZONE", id, venueId, null, Map.of("name", name, "type", zoneType));
        return Map.of("id", id, "cameraId", cameraId, "name", name, "zoneType", zoneType.toUpperCase());
    }

    public List<Map<String, Object>> listZones(UUID actorId, UUID venueId) {
        venueAccess.requireSecurityViewer(venueId, actorId);
        return jdbc.query(
                "SELECT id, camera_id, name, zone_type, polygon_json, restricted_schedule_json, enabled FROM monitoring_zones WHERE venue_id = ? ORDER BY created_at",
                (rs, i) -> Map.of("id", SqlUuid.get(rs, "id"), "cameraId", SqlUuid.get(rs, "camera_id"),
                        "name", rs.getString("name"), "zoneType", rs.getString("zone_type"),
                        "polygonJson", rs.getString("polygon_json"), "scheduleJson", rs.getString("restricted_schedule_json"),
                        "enabled", rs.getBoolean("enabled")),
                venueId
        );
    }

    @Transactional
    public Map<String, Object> upsertRule(UUID actorId, UUID venueId, UUID cameraId, UUID zoneId,
                                          String eventType, boolean enabled, double minConfidence,
                                          int persistenceSeconds, int cooldownSeconds, String severity, String scheduleMode) {
        venueAccess.requireSecurityManager(venueId, actorId);
        String ev = eventType.toUpperCase();
        if (!TemporalRulesEngine.SUPPORTED_EVENT_TYPES.contains(ev)) {
            throw ApiException.badRequest("INVALID_EVENT_TYPE", "Unsupported event type: " + ev);
        }
        Instant now = clock.instant();
        var existing = jdbc.queryForList("SELECT id, rule_version FROM monitoring_rule_configs WHERE camera_id = ? AND event_type = ? AND venue_id = ? LIMIT 1",
                cameraId, ev, venueId);
        UUID id;
        int nextVer = 1;
        if (existing.isEmpty()) {
            id = UUID.randomUUID();
            jdbc.update(
                    "INSERT INTO monitoring_rule_configs (id, camera_id, zone_id, venue_id, event_type, rule_version, enabled, min_confidence, persistence_seconds, cooldown_seconds, severity, schedule_mode, updated_by_user_id, created_at, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    id, cameraId, zoneId, venueId, ev, enabled, minConfidence, persistenceSeconds, cooldownSeconds,
                    severity.toUpperCase(), scheduleMode.toUpperCase(), actorId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
        } else {
            id = com.playgrid.shared.db.SqlUuid.from(existing.get(0).get("id"));
            nextVer = ((Number) existing.get(0).get("rule_version")).intValue() + 1;
            jdbc.update(
                    "UPDATE monitoring_rule_configs SET zone_id = ?, rule_version = ?, enabled = ?, min_confidence = ?, persistence_seconds = ?, cooldown_seconds = ?, severity = ?, schedule_mode = ?, updated_by_user_id = ?, updated_at = ? WHERE id = ?",
                    zoneId, nextVer, enabled, minConfidence, persistenceSeconds, cooldownSeconds,
                    severity.toUpperCase(), scheduleMode.toUpperCase(), actorId, java.sql.Timestamp.from(now), id
            );
        }
        jdbc.update("UPDATE cameras SET config_revision = config_revision + 1 WHERE id = ?", cameraId);
        audit.record(actorId, "MONITORING_RULE_UPDATED", "MONITORING_RULE", id, venueId, null,
                Map.of("eventType", ev, "version", nextVer, "enabled", enabled));
        return Map.of("id", id, "eventType", ev, "ruleVersion", nextVer, "enabled", enabled);
    }

    public List<Map<String, Object>> listRules(UUID actorId, UUID venueId) {
        venueAccess.requireSecurityViewer(venueId, actorId);
        return jdbc.query(
                "SELECT id, camera_id, zone_id, event_type, rule_version, enabled, min_confidence, persistence_seconds, cooldown_seconds, severity, schedule_mode FROM monitoring_rule_configs WHERE venue_id = ? ORDER BY event_type",
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("cameraId", SqlUuid.get(rs, "camera_id")),
                        Map.entry("zoneId", SqlUuid.get(rs, "zone_id") == null ? "" : SqlUuid.get(rs, "zone_id").toString()),
                        Map.entry("eventType", rs.getString("event_type")),
                        Map.entry("ruleVersion", rs.getInt("rule_version")),
                        Map.entry("enabled", rs.getBoolean("enabled")),
                        Map.entry("minConfidence", rs.getDouble("min_confidence")),
                        Map.entry("persistenceSeconds", rs.getInt("persistence_seconds")),
                        Map.entry("cooldownSeconds", rs.getInt("cooldown_seconds")),
                        Map.entry("severity", rs.getString("severity")),
                        Map.entry("scheduleMode", rs.getString("schedule_mode"))
                ),
                venueId
        );
    }

    /** Creates a rotating scoped edge agent token (raw token returned ONCE only; DB stores SHA-256 hash). */
    @Transactional
    public Map<String, Object> issueAgentToken(UUID actorId, UUID venueId, UUID cameraId, String label) {
        venueAccess.requireOwner(venueId, actorId);
        String raw = "pgag_" + HashUtils.randomToken(32);
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        Instant exp = now.plusSeconds(30 * 86400L);
        jdbc.update(
                "INSERT INTO monitoring_agents (id, venue_id, camera_id, label, token_prefix, token_hash, expires_at, created_by_user_id, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, venueId, cameraId, label, raw.substring(0, 12), HashUtils.sha256Hex(raw),
                java.sql.Timestamp.from(exp), actorId, java.sql.Timestamp.from(now)
        );
        audit.record(actorId, "MONITORING_AGENT_ISSUED", "MONITORING_AGENT", id, venueId, null, Map.of("label", label));
        return Map.of("agentId", id, "token", raw, "tokenPrefix", raw.substring(0, 12), "expiresAt", exp.toString(),
                "warning", "Save this token now — it will never be shown again.");
    }

    @Transactional
    public Map<String, Object> revokeAgent(UUID actorId, UUID venueId, UUID agentId) {
        venueAccess.requireOwner(venueId, actorId);
        int updated = jdbc.update("UPDATE monitoring_agents SET revoked_at = ?, revoked_by_user_id = ? WHERE id = ? AND venue_id = ? AND revoked_at IS NULL",
                java.sql.Timestamp.from(clock.instant()), actorId, agentId, venueId);
        if (updated == 0) throw ApiException.notFound("AGENT_NOT_FOUND", "Active agent not found");
        audit.record(actorId, "MONITORING_AGENT_REVOKED", "MONITORING_AGENT", agentId, venueId, null, Map.of());
        return Map.of("agentId", agentId, "status", "REVOKED");
    }

    @Override
    @Transactional
    public Map<String, Object> ingestFromAgent(String rawAgentToken, MonitoringInterfaces.IngestEventPayload payload) {
        AgentScope agent = authenticateAgent(rawAgentToken);
        if (agent.cameraId() != null && !agent.cameraId().equals(payload.cameraId())) {
            throw ApiException.forbidden("AGENT_CAMERA_SCOPE_VIOLATION", "Agent token is not authorized for this camera");
        }
        return processObservation(agent.venueId(), payload, payload.simulated());
    }

    @Transactional
    public Map<String, Object> recordHeartbeat(String rawAgentToken, UUID cameraId, String detectorStatus) {
        AgentScope agent = authenticateAgent(rawAgentToken);
        return applyHeartbeat(agent.venueId(), cameraId, detectorStatus);
    }

    /** Dev-only simulator path — strictly disabled whenever simulator-enabled=false (always false in prod). */
    @Transactional
    public Map<String, Object> simulateObservation(UUID actorId, UUID venueId, MonitoringInterfaces.IngestEventPayload payload) {
        if (!properties.monitoring().simulatorEnabled()) {
            throw ApiException.forbidden("SIMULATOR_DISABLED", "VenueGuard simulator is disabled in this environment");
        }
        venueAccess.requireSecurityManager(venueId, actorId);
        return processObservation(venueId, payload, true);
    }

    @Transactional
    public Map<String, Object> simulateHeartbeat(UUID actorId, UUID venueId, UUID cameraId, String status) {
        if (!properties.monitoring().simulatorEnabled()) {
            throw ApiException.forbidden("SIMULATOR_DISABLED", "VenueGuard simulator is disabled in this environment");
        }
        venueAccess.requireSecurityManager(venueId, actorId);
        return applyHeartbeat(venueId, cameraId, status);
    }

    private Map<String, Object> applyHeartbeat(UUID venueId, UUID cameraId, String rawStatus) {
        var rows = jdbc.query("SELECT area_label, simulated, paused, is_offline_alerted FROM cameras WHERE id = ? AND venue_id = ?",
                (rs, i) -> new Object[]{rs.getString("area_label"), rs.getBoolean("simulated"), rs.getBoolean("paused"), rs.getBoolean("is_offline_alerted")},
                cameraId, venueId);
        if (rows.isEmpty()) throw ApiException.forbidden("CAMERA_VENUE_MISMATCH", "Camera does not belong to authorized venue");
        boolean sim = (Boolean) rows.get(0)[1];
        boolean paused = (Boolean) rows.get(0)[2];
        boolean wasOffline = (Boolean) rows.get(0)[3];
        String nextStatus = paused ? "PAUSED" : (rawStatus != null && Set.of("ONLINE", "DEMO", "DETECTOR_UNAVAILABLE", "OFFLINE").contains(rawStatus.toUpperCase())
                ? rawStatus.toUpperCase() : (sim ? "DEMO" : "ONLINE"));
        Instant now = clock.instant();
        jdbc.update("UPDATE cameras SET last_heartbeat_at = ?, last_heartbeat_status = ?, detector_status = ?, is_offline_alerted = FALSE, updated_at = ? WHERE id = ?",
                java.sql.Timestamp.from(now), nextStatus, nextStatus, java.sql.Timestamp.from(now), cameraId);
        if (wasOffline) {
            outbox.enqueue("VENUEGUARD_CAMERA_HEALTH", "CAMERA", cameraId, Map.of(
                    "venueId", venueId.toString(),
                    "severity", "INFO",
                    "simulated", sim,
                    "title", (sim ? "[SIMULATED] " : "") + "Camera restored: " + rows.get(0)[0],
                    "body", "Camera heartbeat resumed (" + nextStatus + ")."
            ));
        }
        return Map.of("cameraId", cameraId, "detectorStatus", nextStatus, "restored", wasOffline);
    }

    /** Periodically detects stale cameras and emits CAMERA_OFFLINE alert exactly once until restored. */
    @Scheduled(fixedDelayString = "${playgrid.monitoring.health-check-interval-ms:15000}")
    public void scheduledOfflineCheck() {
        try {
            detectStaleCameras();
        } catch (Exception ignored) {}
    }

    @Transactional
    public int detectStaleCameras() {
        Instant now = clock.instant();
        Instant cutoff = now.minusSeconds(properties.monitoring().offlineThresholdSeconds());
        var stale = jdbc.query(
                "SELECT id, venue_id, area_label, simulated FROM cameras WHERE enabled = TRUE AND paused = FALSE AND is_offline_alerted = FALSE AND last_heartbeat_at IS NOT NULL AND last_heartbeat_at < ?",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "id"), SqlUuid.get(rs, "venue_id"), rs.getString("area_label"), rs.getBoolean("simulated")},
                java.sql.Timestamp.from(cutoff)
        );
        for (Object[] c : stale) {
            UUID camId = (UUID) c[0];
            UUID venueId = (UUID) c[1];
            String area = (String) c[2];
            boolean sim = (Boolean) c[3];
            jdbc.update("UPDATE cameras SET detector_status = 'OFFLINE', is_offline_alerted = TRUE, updated_at = ? WHERE id = ?",
                    java.sql.Timestamp.from(now), camId);
            outbox.enqueue("VENUEGUARD_CAMERA_HEALTH", "CAMERA", camId, Map.of(
                    "venueId", venueId.toString(),
                    "severity", "REVIEW",
                    "simulated", sim,
                    "title", (sim ? "[SIMULATED] " : "") + "Camera offline: " + area,
                    "body", "No heartbeat received within " + properties.monitoring().offlineThresholdSeconds() + "s threshold. Distinct from incident alerts."
            ));
        }
        return stale.size();
    }

    private Map<String, Object> processObservation(UUID venueId, MonitoringInterfaces.IngestEventPayload payload, boolean forceSimulated) {
        if (payload.externalEventId() == null || payload.externalEventId().isBlank()) {
            throw ApiException.badRequest("MISSING_EXTERNAL_ID", "externalEventId is required for idempotency");
        }
        if (!TemporalRulesEngine.SUPPORTED_EVENT_TYPES.contains(payload.eventType())) {
            throw ApiException.badRequest("INVALID_EVENT_TYPE", "Unsupported eventType: " + payload.eventType());
        }
        Instant now = clock.instant();
        Instant obsAt = payload.observedAt() != null ? payload.observedAt() : now;
        if (obsAt.isAfter(now.plusSeconds(300))) {
            throw ApiException.badRequest("IMPOSSIBLE_TIMESTAMP", "observedAt cannot be more than 5 minutes in the future");
        }
        // Verify camera belongs to scoped venue (blocks cross-venue spoofing!)
        var camRows = jdbc.query("SELECT area_label, paused, simulated, config_revision FROM cameras WHERE id = ? AND venue_id = ?",
                (rs, i) -> new Object[]{rs.getString("area_label"), rs.getBoolean("paused"), rs.getBoolean("simulated"), rs.getInt("config_revision")},
                payload.cameraId(), venueId);
        if (camRows.isEmpty()) {
            throw ApiException.forbidden("CAMERA_VENUE_MISMATCH", "Camera does not belong to authorized venue");
        }
        boolean paused = (Boolean) camRows.get(0)[1];
        boolean isSimulated = forceSimulated || (Boolean) camRows.get(0)[2];
        if (paused) {
            return Map.of("accepted", false, "reason", "CAMERA_PAUSED", "incidentCreated", false);
        }
        // Idempotent externalEventId check
        var dup = jdbc.queryForList("SELECT id FROM detection_events WHERE venue_id = ? AND external_event_id = ?",
                UUID.class, venueId, payload.externalEventId());
        if (!dup.isEmpty()) {
            return Map.of("accepted", true, "duplicate", true, "detectionEventId", dup.get(0), "incidentCreated", false);
        }

        // Load active rule config or sensible conservative defaults
        var rules = jdbc.query(
                "SELECT id, rule_version, enabled, min_confidence, persistence_seconds, cooldown_seconds, severity, schedule_mode FROM monitoring_rule_configs WHERE camera_id = ? AND event_type = ? ORDER BY rule_version DESC LIMIT 1",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "id"), rs.getInt("rule_version"),
                        new TemporalRulesEngine.RuleSpec(payload.eventType(), rs.getBoolean("enabled"),
                                rs.getDouble("min_confidence"), rs.getInt("persistence_seconds"),
                                rs.getInt("cooldown_seconds"), rs.getString("severity"), rs.getString("schedule_mode"))},
                payload.cameraId(), payload.eventType()
        );
        UUID ruleId = rules.isEmpty() ? null : (UUID) rules.get(0)[0];
        int ruleVersion = rules.isEmpty() ? 1 : (Integer) rules.get(0)[1];
        TemporalRulesEngine.RuleSpec spec = rules.isEmpty()
                ? new TemporalRulesEngine.RuleSpec(payload.eventType(), true, 0.65, 3,
                        properties.monitoring().defaultCooldownSeconds(), "REVIEW",
                        "AFTER_HOURS_PRESENCE".equals(payload.eventType()) ? "CLOSED_HOURS_ONLY" : "ALWAYS")
                : (TemporalRulesEngine.RuleSpec) rules.get(0)[2];

        var normPayload = new MonitoringInterfaces.IngestEventPayload(
                payload.externalEventId(), payload.cameraId(), payload.zoneId(), payload.eventType(),
                obsAt, payload.durationSeconds(), payload.confidence(), payload.suggestedSeverity(),
                payload.modelVersion(), payload.configRevision(), payload.reason(),
                payload.duringClosedHours(), payload.authorizedAccess(), isSimulated, payload.includeSampleEvidence()
        );
        TemporalRulesEngine.EvaluationResult eval = TemporalRulesEngine.evaluate(spec, normPayload);

        UUID evidenceId = null;
        if (eval.triggered() && payload.includeSampleEvidence()) {
            evidenceId = storeSyntheticEvidence(venueId, payload.cameraId(), eval.summaryLabel(), payload.eventType());
        }

        UUID eventId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO detection_events (id, venue_id, camera_id, zone_id, rule_config_id, external_event_id, event_type, simulated, observed_at, ingested_at, duration_seconds, confidence, suggested_severity, rule_version, model_version, config_revision, reason, evidence_object_id) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                eventId, venueId, payload.cameraId(), payload.zoneId(), ruleId, payload.externalEventId(),
                payload.eventType(), isSimulated, java.sql.Timestamp.from(obsAt), java.sql.Timestamp.from(now),
                payload.durationSeconds(), payload.confidence(), eval.severity(), ruleVersion,
                isSimulated ? "SIMULATOR_v1" : payload.modelVersion(),
                payload.configRevision() != null ? payload.configRevision() : (Integer) camRows.get(0)[3],
                eval.reason(), evidenceId
        );

        if (!eval.triggered()) {
            return Map.of("accepted", true, "detectionEventId", eventId, "incidentCreated", false, "ruleDecision", eval.summaryLabel(), "reason", eval.reason());
        }

        // Deduplicate active incident within cooldown window
        String dedupKey = payload.cameraId() + ":" + (payload.zoneId() == null ? "ALL" : payload.zoneId()) + ":" + payload.eventType();
        var activeInc = jdbc.query(
                "SELECT id, event_count FROM security_incidents WHERE venue_id = ? AND dedup_key = ? AND status <> 'RESOLVED' AND cooldown_until >= ? ORDER BY last_seen_at DESC LIMIT 1 FOR UPDATE",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "id"), rs.getInt("event_count")},
                venueId, dedupKey, java.sql.Timestamp.from(obsAt)
        );
        if (!activeInc.isEmpty()) {
            UUID incId = (UUID) activeInc.get(0)[0];
            int newCount = ((Integer) activeInc.get(0)[1]) + 1;
            jdbc.update("UPDATE security_incidents SET event_count = ?, last_seen_at = ?, latest_event_id = ?, cooldown_until = ?, updated_at = ? WHERE id = ?",
                    newCount, java.sql.Timestamp.from(obsAt), eventId,
                    java.sql.Timestamp.from(obsAt.plusSeconds(spec.cooldownSeconds())),
                    java.sql.Timestamp.from(now), incId);
            return Map.of("accepted", true, "detectionEventId", eventId, "incidentCreated", false,
                    "deduplicatedIntoIncidentId", incId, "eventCount", newCount);
        }

        UUID incId = UUID.randomUUID();
        String ref = HashUtils.shortCode("PG-INC");
        jdbc.update(
                "INSERT INTO security_incidents (id, incident_ref, venue_id, camera_id, zone_id, event_type, dedup_key, status, severity, simulated, summary_label, reason, confidence, event_count, first_seen_at, last_seen_at, cooldown_until, latest_event_id, evidence_object_id, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, 'NEW', ?, ?, ?, ?, ?, 1, ?, ?, ?, ?, ?, ?, ?)",
                incId, ref, venueId, payload.cameraId(), payload.zoneId(), payload.eventType(), dedupKey,
                eval.severity(), isSimulated, eval.summaryLabel(), eval.reason(), payload.confidence(),
                java.sql.Timestamp.from(obsAt), java.sql.Timestamp.from(obsAt),
                java.sql.Timestamp.from(obsAt.plusSeconds(spec.cooldownSeconds())),
                eventId, evidenceId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        jdbc.update("INSERT INTO incident_transitions (id, incident_id, from_status, to_status, note, created_at) VALUES (?, ?, NULL, 'NEW', ?, ?)",
                UUID.randomUUID(), incId, "Initial observation requiring human review", java.sql.Timestamp.from(now));

        enqueueIncidentAlert(venueId, incId, eval.severity(), eval.summaryLabel(),
                "Area: " + camRows.get(0)[0] + ". " + eval.reason(), isSimulated, obsAt);

        return Map.of("accepted", true, "detectionEventId", eventId, "incidentCreated", true,
                "incidentId", incId, "incidentRef", ref, "severity", eval.severity(),
                "simulated", isSimulated, "summaryLabel", eval.summaryLabel());
    }

    @Override
    public void enqueueIncidentAlert(UUID venueId, UUID incidentId, String severity, String title,
                                     String body, boolean simulated, Instant producedAt) {
        outbox.enqueue("VENUEGUARD_INCIDENT", "SECURITY_INCIDENT", incidentId, Map.of(
                "venueId", venueId.toString(),
                "incidentId", incidentId.toString(),
                "severity", severity,
                "title", title,
                "body", body,
                "simulated", simulated
        ));
    }

    public List<Map<String, Object>> listIncidents(UUID actorId, UUID venueId, String statusFilter, String typeFilter) {
        venueAccess.requireSecurityViewer(venueId, actorId);
        StringBuilder sql = new StringBuilder(
                "SELECT i.id, i.incident_ref, i.camera_id, c.area_label, c.alias, i.event_type, i.status, i.resolution, i.severity, i.simulated, i.summary_label, i.reason, i.confidence, i.event_count, i.first_seen_at, i.last_seen_at, i.evidence_object_id, i.resolution_note " +
                "FROM security_incidents i JOIN cameras c ON c.id = i.camera_id WHERE i.venue_id = ? ");
        List<Object> params = new java.util.ArrayList<>();
        params.add(venueId);
        if (statusFilter != null && !statusFilter.isBlank()) {
            sql.append("AND i.status = ? ");
            params.add(statusFilter.trim().toUpperCase());
        }
        if (typeFilter != null && !typeFilter.isBlank()) {
            sql.append("AND i.event_type = ? ");
            params.add(typeFilter.trim().toUpperCase());
        }
        sql.append("ORDER BY i.last_seen_at DESC LIMIT 100");
        return jdbc.query(
                sql.toString(),
                (rs, i) -> {
                    UUID evId = SqlUuid.get(rs, "evidence_object_id");
                    return Map.<String, Object>ofEntries(
                            Map.entry("id", SqlUuid.get(rs, "id")),
                            Map.entry("incidentRef", rs.getString("incident_ref")),
                            Map.entry("cameraId", SqlUuid.get(rs, "camera_id")),
                            Map.entry("areaLabel", rs.getString("area_label")),
                            Map.entry("cameraAlias", rs.getString("alias")),
                            Map.entry("eventType", rs.getString("event_type")),
                            Map.entry("status", rs.getString("status")),
                            Map.entry("resolution", rs.getString("resolution") == null ? "" : rs.getString("resolution")),
                            Map.entry("severity", rs.getString("severity")),
                            Map.entry("simulated", rs.getBoolean("simulated")),
                            Map.entry("summaryLabel", rs.getString("summary_label")),
                            Map.entry("reason", rs.getString("reason")),
                            Map.entry("confidence", rs.getObject("confidence") == null ? 0.0 : rs.getDouble("confidence")),
                            Map.entry("eventCount", rs.getInt("event_count")),
                            Map.entry("firstSeenAt", rs.getTimestamp("first_seen_at").toInstant().toString()),
                            Map.entry("lastSeenAt", rs.getTimestamp("last_seen_at").toInstant().toString()),
                            Map.entry("evidenceObjectId", evId == null ? "" : evId.toString()),
                            Map.entry("resolutionNote", rs.getString("resolution_note") == null ? "" : rs.getString("resolution_note"))
                    );
                },
                params.toArray()
        );
    }

    public Map<String, Object> incidentDetail(UUID actorId, UUID venueId, UUID incidentId) {
        venueAccess.requireSecurityViewer(venueId, actorId);
        var rows = listIncidents(actorId, venueId, null, null).stream()
                .filter(m -> incidentId.equals(m.get("id"))).toList();
        if (rows.isEmpty()) throw ApiException.notFound("INCIDENT_NOT_FOUND", "Incident not found");
        var transitions = jdbc.query(
                "SELECT from_status, to_status, resolution, actor_user_id, note, created_at FROM incident_transitions WHERE incident_id = ? ORDER BY created_at",
                (rs, i) -> Map.of(
                        "fromStatus", rs.getString("from_status") == null ? "" : rs.getString("from_status"),
                        "toStatus", rs.getString("to_status"),
                        "resolution", rs.getString("resolution") == null ? "" : rs.getString("resolution"),
                        "note", rs.getString("note") == null ? "" : rs.getString("note"),
                        "createdAt", rs.getTimestamp("created_at").toInstant().toString()
                ),
                incidentId
        );
        return Map.of("incident", rows.get(0), "transitions", transitions,
                "safetyGuidance", "Follow venue procedures and avoid direct confrontation. Contact local emergency services directly if immediate physical danger is observed.");
    }

    @Override
    @Transactional
    public Map<String, Object> transitionIncident(UUID actorId, UUID venueId, UUID incidentId,
                                                  String targetStatus, String resolution, String note) {
        venueAccess.requireSecurityViewer(venueId, actorId);
        String target = targetStatus.toUpperCase();
        var rows = jdbc.query("SELECT status FROM security_incidents WHERE id = ? AND venue_id = ? FOR UPDATE",
                (rs, i) -> rs.getString("status"), incidentId, venueId);
        if (rows.isEmpty()) throw ApiException.notFound("INCIDENT_NOT_FOUND", "Incident not found in this venue");
        String current = rows.get(0);
        if (!INCIDENT_TRANSITIONS.getOrDefault(current, Set.of()).contains(target)) {
            throw ApiException.conflict("INVALID_INCIDENT_TRANSITION", "Cannot transition incident from " + current + " to " + target);
        }
        if ("RESOLVED".equals(target) && (resolution == null || !VALID_RESOLUTIONS.contains(resolution.toUpperCase()))) {
            throw ApiException.badRequest("RESOLUTION_REQUIRED", "Resolution must be BENIGN, CONFIRMED_BY_HUMAN, UNDETERMINED, or FALSE_POSITIVE");
        }
        Instant now = clock.instant();
        String normRes = resolution == null ? null : resolution.toUpperCase();
        if ("ACKNOWLEDGED".equals(target)) {
            jdbc.update("UPDATE security_incidents SET status = ?, acknowledged_by_user_id = ?, acknowledged_at = ?, updated_at = ? WHERE id = ?",
                    target, actorId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), incidentId);
        } else if ("RESOLVED".equals(target)) {
            jdbc.update("UPDATE security_incidents SET status = ?, resolution = ?, resolution_note = ?, resolved_by_user_id = ?, resolved_at = ?, updated_at = ? WHERE id = ?",
                    target, normRes, note, actorId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), incidentId);
        } else {
            jdbc.update("UPDATE security_incidents SET status = ?, resolution_note = COALESCE(?, resolution_note), updated_at = ? WHERE id = ?",
                    target, note, java.sql.Timestamp.from(now), incidentId);
        }
        jdbc.update("INSERT INTO incident_transitions (id, incident_id, from_status, to_status, resolution, actor_user_id, note, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), incidentId, current, target, normRes, actorId, note, java.sql.Timestamp.from(now));
        audit.record(actorId, "INCIDENT_" + target, "SECURITY_INCIDENT", incidentId, venueId, null,
                Map.of("from", current, "to", target, "resolution", normRes == null ? "" : normRes));
        return Map.of("incidentId", incidentId, "status", target, "resolution", normRes == null ? "" : normRes);
    }

    /** Generates a clean, non-sensitive illustrative SVG placeholder labeled SIMULATED (never real CCTV footage). */
    @Override
    @Transactional
    public UUID storeSyntheticEvidence(UUID venueId, UUID cameraId, String label, String eventType) {
        String svg = "<svg xmlns='http://www.w3.org/2000/svg' width='640' height='360' viewBox='0 0 640 360'>" +
                "<rect width='640' height='360' fill='#1f2937'/>" +
                "<rect x='24' y='24' width='592' height='312' fill='none' stroke='#f59e0b' stroke-width='3' stroke-dasharray='10 6'/>" +
                "<text x='48' y='80' fill='#fbbf24' font-family='monospace' font-size='22' font-weight='bold'>SIMULATED ILLUSTRATIVE FRAME — NO REAL CCTV</text>" +
                "<text x='48' y='130' fill='#e5e7eb' font-family='sans-serif' font-size='18'>Event: " + eventType.replaceAll("[^A-Z_]", "") + "</text>" +
                "<text x='48' y='170' fill='#d1d5db' font-family='sans-serif' font-size='15'>" + label.replaceAll("[<>'\"&]", "") + "</text>" +
                "<text x='48' y='240' fill='#9ca3af' font-family='monospace' font-size='13'>Human confirmation required. Not an accusation or identity check.</text>" +
                "<text x='48' y='275' fill='#9ca3af' font-family='monospace' font-size='13'>Generated UTC: " + clock.instant() + "</text>" +
                "</svg>";
        StorageService.StoredObject obj = storage.store("venueguard", "image/svg+xml", svg.getBytes(StandardCharsets.UTF_8));
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        Instant retUntil = now.plus(Duration.ofDays(properties.storage().evidenceRetentionDays()));
        jdbc.update(
                "INSERT INTO evidence_objects (id, venue_id, camera_id, object_key, content_type, byte_size, duration_seconds, simulated, label, retention_until, legal_hold, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, 0, TRUE, ?, ?, FALSE, ?)",
                id, venueId, cameraId, obj.objectKey(), obj.contentType(), obj.byteSize(), label,
                java.sql.Timestamp.from(retUntil), java.sql.Timestamp.from(now)
        );
        return id;
    }

    @Override
    public String createSignedAccessPath(UUID evidenceId, UUID venueId) {
        long exp = clock.instant().plusSeconds(properties.storage().evidenceLinkTtlSeconds()).getEpochSecond();
        String sig = signEvidence(evidenceId, venueId, exp);
        return "/api/v1/monitoring/evidence/signed/" + evidenceId + "?exp=" + exp + "&sig=" + sig;
    }

    @Transactional
    public Map<String, Object> requestEvidenceLink(UUID actorId, UUID venueId, UUID evidenceId, String purpose) {
        venueAccess.requireEvidenceViewer(venueId, actorId);
        var rows = jdbc.query("SELECT deleted_at, simulated, label, retention_until FROM evidence_objects WHERE id = ? AND venue_id = ?",
                (rs, i) -> new Object[]{rs.getTimestamp("deleted_at"), rs.getBoolean("simulated"), rs.getString("label"), rs.getTimestamp("retention_until").toInstant()},
                evidenceId, venueId);
        if (rows.isEmpty()) throw ApiException.notFound("EVIDENCE_NOT_FOUND", "Evidence object not found");
        if (rows.get(0)[0] != null) throw ApiException.notFound("EVIDENCE_PURGED", "Evidence expired or deleted");
        jdbc.update("INSERT INTO evidence_access_logs (id, evidence_object_id, venue_id, actor_user_id, action, purpose, created_at) VALUES (?, ?, ?, ?, 'VIEW', ?, ?)",
                UUID.randomUUID(), evidenceId, venueId, actorId,
                purpose == null || purpose.isBlank() ? "Owner incident review" : purpose, java.sql.Timestamp.from(clock.instant()));
        return Map.of(
                "signedPath", createSignedAccessPath(evidenceId, venueId),
                "ttlSeconds", properties.storage().evidenceLinkTtlSeconds(),
                "simulated", rows.get(0)[1],
                "label", rows.get(0)[2],
                "retentionUntil", rows.get(0)[3].toString()
        );
    }

    public EvidenceBlob fetchSignedEvidence(UUID evidenceId, long exp, String sig) {
        if (exp < clock.instant().getEpochSecond()) {
            throw ApiException.forbidden("EVIDENCE_LINK_EXPIRED", "Signed evidence link expired");
        }
        var rows = jdbc.query("SELECT venue_id, object_key, content_type, deleted_at FROM evidence_objects WHERE id = ?",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "venue_id"), rs.getString("object_key"), rs.getString("content_type"), rs.getTimestamp("deleted_at")},
                evidenceId);
        if (rows.isEmpty() || rows.get(0)[3] != null) throw ApiException.notFound("EVIDENCE_NOT_FOUND", "Evidence unavailable");
        UUID venueId = (UUID) rows.get(0)[0];
        String expected = signEvidence(evidenceId, venueId, exp);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), (sig == null ? "" : sig).getBytes(StandardCharsets.UTF_8))) {
            throw ApiException.forbidden("INVALID_SIGNATURE", "Signed evidence token invalid");
        }
        try (var in = storage.read((String) rows.get(0)[1])) {
            return new EvidenceBlob((String) rows.get(0)[2], in.readAllBytes());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot stream evidence bytes", e);
        }
    }

    @Scheduled(fixedDelayString = "${playgrid.storage.purge-interval-ms:3600000}")
    public void scheduledPurgeExpiredEvidence() {
        try {
            purgeExpiredEvidence();
        } catch (Exception ignored) {}
    }

    @Transactional
    public int purgeExpiredEvidence() {
        Instant now = clock.instant();
        var expired = jdbc.query(
                "SELECT id, object_key FROM evidence_objects WHERE deleted_at IS NULL AND legal_hold = FALSE AND retention_until <= ?",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "id"), rs.getString("object_key")},
                java.sql.Timestamp.from(now)
        );
        for (Object[] row : expired) {
            storage.delete((String) row[1]);
            jdbc.update("UPDATE evidence_objects SET deleted_at = ? WHERE id = ?", java.sql.Timestamp.from(now), row[0]);
        }
        return expired.size();
    }

    private AgentScope authenticateAgent(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw ApiException.unauthorized("AGENT_TOKEN_MISSING", "X-Agent-Token header required");
        }
        Instant now = clock.instant();
        var rows = jdbc.query(
                "SELECT id, venue_id, camera_id, expires_at, revoked_at FROM monitoring_agents WHERE token_hash = ?",
                (rs, i) -> new Object[]{
                        SqlUuid.get(rs, "id"), SqlUuid.get(rs, "venue_id"),
                        SqlUuid.get(rs, "camera_id"), rs.getTimestamp("expires_at").toInstant(),
                        rs.getTimestamp("revoked_at")
                },
                HashUtils.sha256Hex(rawToken.trim())
        );
        if (rows.isEmpty()) throw ApiException.unauthorized("AGENT_TOKEN_INVALID", "Invalid agent token");
        Object[] r = rows.get(0);
        if (r[4] != null || !((Instant) r[3]).isAfter(now)) {
            throw ApiException.unauthorized("AGENT_TOKEN_REVOKED", "Agent token is revoked or expired");
        }
        jdbc.update("UPDATE monitoring_agents SET last_seen_at = ? WHERE id = ?", java.sql.Timestamp.from(now), r[0]);
        return new AgentScope((UUID) r[0], (UUID) r[1], (UUID) r[2]);
    }

    private String signEvidence(UUID evidenceId, UUID venueId, long exp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.jwt().secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] out = mac.doFinal((evidenceId + ":" + venueId + ":" + exp).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC signing unavailable", e);
        }
    }

    private record AgentScope(UUID agentId, UUID venueId, UUID cameraId) {}
    public record EvidenceBlob(String contentType, byte[] bytes) {}
}
