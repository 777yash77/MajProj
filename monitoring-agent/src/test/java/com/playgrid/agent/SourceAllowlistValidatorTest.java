package com.playgrid.agent;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class SourceAllowlistValidatorTest {

    @Test
    void enforcesSchemeAndHostAllowlist() {
        assertDoesNotThrow(() -> SourceAllowlistValidator.validate("rtsp://192.168.1.50:554/stream1", Set.of("192.168.1.50")));
        assertDoesNotThrow(() -> SourceAllowlistValidator.validate("file:///opt/playgrid/clips/sample.mp4", Set.of()));
        assertThrows(IllegalArgumentException.class, () -> SourceAllowlistValidator.validate("http://evil.internal/secret", Set.of("evil.internal")));
        assertThrows(IllegalArgumentException.class, () -> SourceAllowlistValidator.validate("rtsp://unlisted.cam:554/s", Set.of("192.168.1.50")));
        assertThrows(IllegalArgumentException.class, () -> SourceAllowlistValidator.validate("file:///opt/../etc/passwd", Set.of()));
    }

    @Test
    void unavailableDetectorReportsTruthfulStatus() {
        var d = new SourceAllowlistValidator.UnavailableDetectorAdapter();
        assertFalse(d.available());
        assertTrue(d.capabilities().isEmpty());
        assertTrue(d.statusMessage().contains("DETECTOR_UNAVAILABLE"));
    }
}
