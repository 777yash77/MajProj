package com.playgrid.shared.security;

import com.playgrid.shared.config.PlayGridProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
    private final SecretKey key;
    private final String issuer;
    private final long accessTtlSeconds;
    private final Clock clock;

    public JwtTokenService(PlayGridProperties properties, Clock clock, org.springframework.core.env.Environment env) {
        this.issuer = properties.jwt().issuer();
        this.accessTtlSeconds = properties.jwt().accessTtlSeconds();
        this.clock = clock;
        String raw = properties.jwt().secret();
        if (env.matchesProfiles("prod") && (raw == null || raw.isBlank() || raw.contains("DEV_ONLY") || raw.length() < 32)) {
            throw new IllegalStateException("Production profile requires a strong JWT_SECRET environment variable (>= 32 chars, non-default).");
        }
        this.key = deriveKey(raw);
    }

    private SecretKey deriveKey(String rawSecret) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(rawSecret.getBytes(StandardCharsets.UTF_8));
            return Keys.hmacShaKeyFor(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to initialize JWT signing key", e);
        }
    }

    public String createAccessToken(AuthPrincipal principal) {
        Instant now = clock.instant();
        Instant exp = now.plusSeconds(accessTtlSeconds);
        return Jwts.builder()
                .issuer(issuer)
                .subject(principal.userId().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .claim("email", principal.email())
                .claim("pid", principal.publicPlayerId())
                .claim("name", principal.displayName())
                .claim("roles", principal.roles())
                .signWith(key)
                .compact();
    }

    public long getAccessTtlSeconds() {
        return accessTtlSeconds;
    }

    @SuppressWarnings("unchecked")
    public AuthPrincipal parseAccessToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            UUID userId = UUID.fromString(claims.getSubject());
            String email = claims.get("email", String.class);
            String pid = claims.get("pid", String.class);
            String name = claims.get("name", String.class);
            List<String> roleList = claims.get("roles", List.class);
            Set<String> roles = roleList == null ? Set.of() : new LinkedHashSet<>(roleList);
            return new AuthPrincipal(userId, email, pid, name, roles);
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
