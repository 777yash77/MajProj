package com.playgrid.shared.security;

import com.playgrid.shared.config.PlayGridProperties;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    private final JwtTokenService jwtTokenService;
    private final PlayGridProperties properties;

    public SecurityConfig(JwtTokenService jwtTokenService, PlayGridProperties properties) {
        this.jwtTokenService = jwtTokenService;
        this.properties = properties;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // Stateless Bearer access JWTs + SameSite HttpOnly refresh cookie checked on /auth/refresh.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h
                        .frameOptions(f -> f.deny())
                        .contentTypeOptions(c -> {})
                        .referrerPolicy(r -> r.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) -> {
                            res.setStatus(401);
                            res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                            res.getWriter().write("{\"title\":\"UNAUTHENTICATED\",\"status\":401,\"code\":\"UNAUTHENTICATED\",\"detail\":\"Authentication required\"}");
                        })
                        .accessDeniedHandler((req, res, denEx) -> {
                            res.setStatus(403);
                            res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                            res.getWriter().write("{\"title\":\"FORBIDDEN\",\"status\":403,\"code\":\"FORBIDDEN\",\"detail\":\"Access denied\"}");
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/api/v1/openapi/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout", "/api/v1/auth/recovery/**").permitAll()
                        // Edge agent endpoints validate rotating scoped agent tokens directly inside MonitoringAgentAuthService
                        .requestMatchers(HttpMethod.POST, "/api/v1/monitoring/agents/events", "/api/v1/monitoring/agents/heartbeat").permitAll()
                        // Short-lived signed evidence access link validates HMAC signature + expiry directly
                        .requestMatchers(HttpMethod.GET, "/api/v1/monitoring/evidence/signed/**").permitAll()
                        // Public read-only discovery endpoints (non-sensitive fields only)
                        .requestMatchers(HttpMethod.GET, "/api/v1/sports/**", "/api/v1/districts/**", "/api/v1/venues", "/api/v1/venues/*", "/api/v1/venues/*/availability", "/api/v1/subscriptions/plans", "/api/v1/standings/**", "/api/v1/teams", "/api/v1/teams/*", "/api/v1/teams/*/photo", "/api/v1/teams/*/cover", "/api/v1/clubs", "/api/v1/clubs/*", "/api/v1/clubs/*/logo", "/api/v1/clubs/*/cover", "/api/v1/players", "/api/v1/players/*", "/api/v1/players/*/overview", "/api/v1/players/*/photo", "/api/v1/players/*/cover", "/api/v1/posts", "/api/v1/posts/*/photo", "/api/v1/posts/gallery/*", "/api/v1/contracts", "/api/v1/contracts/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/challenges", "/api/v1/challenges/*").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasAnyRole("PLATFORM_ADMIN", "MODERATOR")
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().denyAll()
                )
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenService), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.cors().allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Correlation-Id", "X-Idempotency-Key", "X-Agent-Token"));
        config.setExposedHeaders(List.of("X-Correlation-Id"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
