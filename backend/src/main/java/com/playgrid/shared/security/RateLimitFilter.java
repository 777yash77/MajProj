package com.playgrid.shared.security;

import com.playgrid.shared.config.PlayGridProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Lightweight local sliding-window rate limiter for auth, invitations, posts, and incident ingestion endpoints.
 * Documented as single-instance MVP protection (use Redis/gateway limiter for multi-node production).
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private final int loginPerMinute;
    private final int writesPerMinute;
    private final Map<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public RateLimitFilter(PlayGridProperties properties) {
        this.loginPerMinute = properties.rateLimit().loginPerMinute();
        this.writesPerMinute = properties.rateLimit().writesPerMinute();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        String method = request.getMethod();
        int limit = 0;
        String bucketName = null;

        if ("POST".equalsIgnoreCase(method) && uri.startsWith("/api/v1/auth/login")) {
            limit = loginPerMinute;
            bucketName = "login";
        } else if ("POST".equalsIgnoreCase(method) && uri.startsWith("/api/v1/auth/register")) {
            limit = loginPerMinute;
            bucketName = "register";
        } else if ("POST".equalsIgnoreCase(method) && (
                uri.contains("/invitations") || uri.startsWith("/api/v1/posts") || uri.startsWith("/api/v1/monitoring/agents/events"))) {
            limit = writesPerMinute;
            bucketName = "write";
        }

        if (bucketName != null && !allow(bucketName + ":" + request.getRemoteAddr(), limit)) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("{\"title\":\"RATE_LIMITED\",\"status\":429,\"code\":\"RATE_LIMITED\",\"detail\":\"Too many requests; please retry shortly\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean allow(String key, int maxPerMinute) {
        long now = Instant.now().toEpochMilli();
        long cutoff = now - 60_000L;
        if (buckets.size() > 1000) {
            buckets.entrySet().removeIf(entry -> {
                Deque<Long> q = entry.getValue();
                synchronized (q) {
                    while (!q.isEmpty() && q.peekFirst() < cutoff) {
                        q.pollFirst();
                    }
                    return q.isEmpty();
                }
            });
            if (buckets.size() > 10_000) {
                return false; // Hard cap against memory exhaustion from spoofed source IP floods
            }
        }
        Deque<Long> dq = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (dq) {
            while (!dq.isEmpty() && dq.peekFirst() < cutoff) {
                dq.pollFirst();
            }
            if (dq.size() >= maxPerMinute) {
                return false;
            }
            dq.addLast(now);
            return true;
        }
    }
}
