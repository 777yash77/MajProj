package com.playgrid.monitoring;

import static org.junit.jupiter.api.Assertions.*;

import com.playgrid.monitoring.domain.MonitoringInterfaces;
import com.playgrid.monitoring.domain.TemporalRulesEngine;
import com.playgrid.shared.error.ApiException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TemporalRulesEngineTest {

    @Test
    void suppressesTransientAndLowConfidenceObservations() {
        var rule = new TemporalRulesEngine.RuleSpec("POTENTIAL_ALTERCATION", true, 0.75, 4, 60, "URGENT", "ALWAYS");
        var shortContact = new MonitoringInterfaces.IngestEventPayload(
                "evt-1", UUID.randomUUID(), null, "POTENTIAL_ALTERCATION", Instant.now(),
                2, 0.85, null, "SIMULATOR_v1", 1, "Normal tackle", false, false, true, false);
        assertFalse(TemporalRulesEngine.evaluate(rule, shortContact).triggered());

        var lowConf = new MonitoringInterfaces.IngestEventPayload(
                "evt-2", UUID.randomUUID(), null, "POTENTIAL_ALTERCATION", Instant.now(),
                6, 0.45, null, "SIMULATOR_v1", 1, "Group celebration", false, false, true, false);
        assertFalse(TemporalRulesEngine.evaluate(rule, lowConf).triggered());
    }

    @Test
    void suppressesAuthorizedAccessAndOpenHoursForAfterHoursRule() {
        var rule = new TemporalRulesEngine.RuleSpec("AFTER_HOURS_PRESENCE", true, 0.70, 3, 60, "REVIEW", "CLOSED_HOURS_ONLY");
        var openHours = new MonitoringInterfaces.IngestEventPayload(
                "evt-3", UUID.randomUUID(), UUID.randomUUID(), "AFTER_HOURS_PRESENCE", Instant.now(),
                10, 0.90, null, "SIMULATOR_v1", 1, "Normal booking", false, false, true, false);
        assertFalse(TemporalRulesEngine.evaluate(rule, openHours).triggered());

        var staffCleaning = new MonitoringInterfaces.IngestEventPayload(
                "evt-4", UUID.randomUUID(), UUID.randomUUID(), "AFTER_HOURS_PRESENCE", Instant.now(),
                10, 0.90, null, "SIMULATOR_v1", 1, "Authorized cleaning", true, true, true, false);
        assertFalse(TemporalRulesEngine.evaluate(rule, staffCleaning).triggered());

        var triggered = new MonitoringInterfaces.IngestEventPayload(
                "evt-5", UUID.randomUUID(), UUID.randomUUID(), "AFTER_HOURS_PRESENCE", Instant.now(),
                8, 0.82, null, "SIMULATOR_v1", 1, "Unscheduled presence", true, false, true, false);
        var eval = TemporalRulesEngine.evaluate(rule, triggered);
        assertTrue(eval.triggered());
        assertTrue(eval.summaryLabel().contains("[SIMULATED]"));
        assertFalse(eval.summaryLabel().toLowerCase().contains("crime"));
    }

    @Test
    void polygonValidationRejectsOutOfRangeCoordinates() {
        assertDoesNotThrow(() -> TemporalRulesEngine.validateNormalizedPolygon("[{\"x\":0.1,\"y\":0.1},{\"x\":0.9,\"y\":0.1},{\"x\":0.9,\"y\":0.9}]"));
        assertThrows(ApiException.class, () -> TemporalRulesEngine.validateNormalizedPolygon("[{\"x\":0.1,\"y\":0.1},{\"x\":1.5,\"y\":0.1},{\"x\":0.9,\"y\":0.9}]"));
        assertThrows(ApiException.class, () -> TemporalRulesEngine.validateNormalizedPolygon("[{\"x\":0.1,\"y\":0.1},{\"x\":0.9,\"y\":0.9}]"));
    }
}
