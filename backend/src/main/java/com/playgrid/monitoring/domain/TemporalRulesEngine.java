package com.playgrid.monitoring.domain;

import com.fasterxml.jackson.databind.JsonNode;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.JsonUtils;
import java.util.Set;

/**
 * Transparent deterministic temporal rules engine for VenueGuard.
 * All outputs are neutral review observations requiring human confirmation — never crime accusations.
 */
public final class TemporalRulesEngine {
    public static final Set<String> SUPPORTED_EVENT_TYPES = Set.of(
            "POTENTIAL_ALTERCATION",
            "RESTRICTED_ZONE_ENTRY",
            "AFTER_HOURS_PRESENCE",
            "PROTECTED_OBJECT_REMOVAL",
            "CAMERA_TAMPER_OR_OBSTRUCTION"
    );

    private TemporalRulesEngine() {}

    public record RuleSpec(
            String eventType,
            boolean enabled,
            double minConfidence,
            int persistenceSeconds,
            int cooldownSeconds,
            String severity,
            String scheduleMode // ALWAYS, CLOSED_HOURS_ONLY, SCHEDULED_RESTRICTED
    ) {}

    public record EvaluationResult(
            boolean triggered,
            String severity,
            String summaryLabel,
            String reason
    ) {}

    public static EvaluationResult evaluate(RuleSpec rule, MonitoringInterfaces.IngestEventPayload obs) {
        if (!rule.enabled()) {
            return new EvaluationResult(false, "INFO", "Rule disabled", "Monitoring rule is disabled by owner");
        }
        if (obs.authorizedAccess()) {
            return new EvaluationResult(false, "INFO", "Authorized access", "Observation suppressed: authorized staff/booking schedule active");
        }
        if ("CLOSED_HOURS_ONLY".equals(rule.scheduleMode()) && !obs.duringClosedHours()) {
            return new EvaluationResult(false, "INFO", "Outside restricted schedule", "Suppressed during open venue hours");
        }
        if (obs.durationSeconds() < rule.persistenceSeconds()) {
            return new EvaluationResult(false, "INFO", "Below persistence threshold",
                    String.format("Transient observation (%ds < %ds persistence); benign motion ignored",
                            obs.durationSeconds(), rule.persistenceSeconds()));
        }
        double conf = obs.confidence() == null ? 0.0 : obs.confidence();
        if (conf < rule.minConfidence()) {
            return new EvaluationResult(false, "INFO", "Below confidence threshold",
                    String.format("Observation confidence %.2f < %.2f threshold; normal sports contact/motion ignored",
                            conf, rule.minConfidence()));
        }
        String label = neutralSummaryLabel(obs.eventType(), obs.simulated());
        String detail = String.format("%s | duration=%ds (threshold %ds), conf=%.2f (threshold %.2f, not calibrated crime probability). Requires human review.",
                obs.reason() != null && !obs.reason().isBlank() ? obs.reason() : "Rule threshold met",
                obs.durationSeconds(), rule.persistenceSeconds(), conf, rule.minConfidence());
        String sev = obs.suggestedSeverity() != null && Set.of("INFO", "REVIEW", "URGENT").contains(obs.suggestedSeverity())
                ? obs.suggestedSeverity() : rule.severity();
        return new EvaluationResult(true, sev, label, detail);
    }

    /** Neutral, non-accusatory phrasing required by VenueGuard safety guidelines. */
    public static String neutralSummaryLabel(String eventType, boolean simulated) {
        String prefix = simulated ? "[SIMULATED] " : "";
        return prefix + switch (eventType) {
            case "POTENTIAL_ALTERCATION" -> "Potential unusual sustained close interaction (review required)";
            case "RESTRICTED_ZONE_ENTRY" -> "Potential entry into restricted zone (review required)";
            case "AFTER_HOURS_PRESENCE" -> "Potential after-hours presence detected (review required)";
            case "PROTECTED_OBJECT_REMOVAL" -> "Possible equipment absence / boundary crossing (not confirmed theft)";
            case "CAMERA_TAMPER_OR_OBSTRUCTION" -> "Possible camera view obstruction (health warning)";
            default -> "Observation requiring owner review";
        };
    }

    /** Validates polygon JSON contains at least 3 vertices with normalized coordinates in [0, 1]. */
    public static void validateNormalizedPolygon(String polygonJson) {
        try {
            JsonNode arr = JsonUtils.mapper().readTree(polygonJson);
            if (!arr.isArray() || arr.size() < 3) {
                throw ApiException.badRequest("INVALID_POLYGON", "Zone polygon must have at least 3 vertices");
            }
            for (JsonNode pt : arr) {
                if (!pt.has("x") || !pt.has("y")) {
                    throw ApiException.badRequest("INVALID_POLYGON", "Each polygon vertex must specify numeric x and y");
                }
                double x = pt.get("x").asDouble(-1);
                double y = pt.get("y").asDouble(-1);
                if (x < 0.0 || x > 1.0 || y < 0.0 || y > 1.0) {
                    throw ApiException.badRequest("INVALID_POLYGON", "Polygon coordinates must be normalized within [0, 1]");
                }
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("INVALID_POLYGON", "Malformed polygon JSON");
        }
    }
}
