package com.playgrid.shared.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "playgrid")
public record PlayGridProperties(
        String timezone,
        String currency,
        JwtProperties jwt,
        CorsProperties cors,
        CookieProperties cookie,
        StorageProperties storage,
        BookingProperties booking,
        MonitoringProperties monitoring,
        OutboxProperties outbox,
        NotificationProperties notifications,
        PaymentProperties payment,
        SeedProperties seed,
        RecoveryProperties recovery,
        RankingProperties ranking,
        RateLimitProperties rateLimit
) {
    public record JwtProperties(String secret, long accessTtlSeconds, long refreshTtlSeconds, String issuer) {}
    public record CorsProperties(List<String> allowedOrigins) {}
    public record CookieProperties(boolean secure, String sameSite, String refreshName) {}
    public record StorageProperties(String root, long maxUploadBytes, int evidenceRetentionDays, int evidenceLinkTtlSeconds) {}
    public record BookingProperties(int holdTtlMinutes, long expiryCheckIntervalMs) {}
    public record MonitoringProperties(boolean simulatorEnabled, int offlineThresholdSeconds, int defaultCooldownSeconds, long healthCheckIntervalMs) {}
    public record OutboxProperties(long pollIntervalMs, int batchSize) {}
    public record NotificationProperties(boolean fcmEnabled, String fcmProjectId) {}
    public record PaymentProperties(String mode) {}
    public record SeedProperties(boolean demoData) {}
    public record RecoveryProperties(boolean devLogEnabled) {}
    public record RankingProperties(int eloSeed, int eloKFactor, int ratingGapZeroScore, int provisionalMinFixtures, int championshipMinFixtures) {}
    public record RateLimitProperties(int loginPerMinute, int writesPerMinute) {}
}
