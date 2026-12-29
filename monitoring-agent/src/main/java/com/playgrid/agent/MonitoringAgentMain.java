package com.playgrid.agent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Optional CLI replay runner that posts synthetic, clearly-labeled observations
 * to PlayGrid backend /api/v1/monitoring/agents/events using a scoped X-Agent-Token.
 */
public final class MonitoringAgentMain {
    private MonitoringAgentMain() {}

    public static void main(String[] args) throws Exception {
        var detector = new SourceAllowlistValidator.UnavailableDetectorAdapter();
        System.out.println("[PlayGrid VenueGuard Edge Agent]");
        System.out.println("Detector status: " + detector.statusMessage());

        String backendUrl = System.getenv().getOrDefault("PLAYGRID_BACKEND_URL", "http://localhost:8080");
        String agentToken = System.getenv("PLAYGRID_AGENT_TOKEN");
        String cameraId = System.getenv("PLAYGRID_CAMERA_ID");
        if (agentToken == null || agentToken.isBlank() || cameraId == null || cameraId.isBlank()) {
            System.out.println("Set PLAYGRID_AGENT_TOKEN and PLAYGRID_CAMERA_ID to send synthetic replay events.");
            return;
        }
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        String hbJson = String.format("{\"cameraId\":\"%s\",\"detectorStatus\":\"DETECTOR_UNAVAILABLE\"}", cameraId);
        post(client, backendUrl + "/api/v1/monitoring/agents/heartbeat", agentToken, hbJson);

        String evtJson = String.format(
                "{\"externalEventId\":\"agent-demo-%s\",\"cameraId\":\"%s\",\"eventType\":\"AFTER_HOURS_PRESENCE\"," +
                "\"observedAt\":\"%s\",\"durationSeconds\":8,\"confidence\":0.82,\"suggestedSeverity\":\"REVIEW\"," +
                "\"modelVersion\":\"REPLAY_CLI_v1\",\"reason\":\"Synthetic edge-agent replay (NOT real CV detection)\"," +
                "\"duringClosedHours\":true,\"authorizedAccess\":false,\"simulated\":true,\"includeSampleEvidence\":true}",
                UUID.randomUUID().toString().substring(0, 8), cameraId, Instant.now()
        );
        post(client, backendUrl + "/api/v1/monitoring/agents/events", agentToken, evtJson);
    }

    private static void post(HttpClient client, String url, String token, String body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("X-Agent-Token", token)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        System.out.println("POST " + url + " -> HTTP " + res.statusCode() + " " + res.body());
    }
}
