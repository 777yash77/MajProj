package com.playgrid.identity.api;

import com.playgrid.identity.application.AuthService;
import com.playgrid.shared.config.PlayGridProperties;
import com.playgrid.shared.security.AuthPrincipal;
import com.playgrid.shared.security.CurrentUser;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService authService;
    private final PlayGridProperties properties;

    public AuthController(AuthService authService, PlayGridProperties properties) {
        this.authService = authService;
        this.properties = properties;
    }

    @PostMapping("/auth/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req, HttpServletResponse res) {
        AuthService.AuthResult result = authService.register(
                req.email(), req.password(), req.displayName(), req.adultConfirmed(),
                req.districtId(), Boolean.TRUE.equals(req.registerAsVenueOwner()), req.clientType()
        );
        attachRefreshCookie(res, result.refreshToken());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(result));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req, HttpServletResponse res) {
        AuthService.AuthResult result = authService.login(req.email(), req.password(), req.clientType());
        attachRefreshCookie(res, result.refreshToken());
        return ResponseEntity.ok(toResponse(result));
    }

    @PostMapping("/auth/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody(required = false) RefreshRequest req,
                                                HttpServletRequest request, HttpServletResponse res) {
        String token = (req != null && req.refreshToken() != null && !req.refreshToken().isBlank())
                ? req.refreshToken()
                : readCookie(request, properties.cookie().refreshName());
        String clientType = req != null ? req.clientType() : "WEB";
        AuthService.AuthResult result = authService.refresh(token, clientType);
        attachRefreshCookie(res, result.refreshToken());
        return ResponseEntity.ok(toResponse(result));
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Map<String, String>> logout(@RequestBody(required = false) RefreshRequest req,
                                                      HttpServletRequest request, HttpServletResponse res) {
        String token = (req != null && req.refreshToken() != null)
                ? req.refreshToken()
                : readCookie(request, properties.cookie().refreshName());
        UUID userId = CurrentUser.getOptional().map(AuthPrincipal::userId).orElse(null);
        authService.logout(token, userId);
        clearRefreshCookie(res);
        return ResponseEntity.ok(Map.of("status", "logged_out"));
    }

    @PostMapping("/auth/recovery/request")
    public ResponseEntity<Map<String, Object>> requestRecovery(@Valid @RequestBody RecoveryRequest req) {
        String devToken = authService.requestRecovery(req.email());
        if (devToken != null && properties.recovery().devLogEnabled()) {
            return ResponseEntity.ok(Map.of(
                    "status", "recovery_requested",
                    "adapter", "DEV_TEST_ONLY",
                    "devResetToken", devToken
            ));
        }
        return ResponseEntity.ok(Map.of("status", "recovery_requested"));
    }

    @PostMapping("/auth/recovery/confirm")
    public ResponseEntity<Map<String, String>> confirmRecovery(@Valid @RequestBody RecoveryConfirmRequest req) {
        authService.confirmRecovery(req.token(), req.newPassword());
        return ResponseEntity.ok(Map.of("status", "password_updated"));
    }

    @GetMapping("/me")
    public MeResponse me() {
        AuthPrincipal p = CurrentUser.require();
        Set<String> freshRoles = authService.loadRoles(p.userId());
        return new MeResponse(p.userId(), p.publicPlayerId(), p.email(), p.displayName(), freshRoles);
    }

    private AuthResponse toResponse(AuthService.AuthResult r) {
        AuthPrincipal p = r.principal();
        return new AuthResponse(r.accessToken(), r.expiresInSeconds(), r.refreshToken(),
                new MeResponse(p.userId(), p.publicPlayerId(), p.email(), p.displayName(), p.roles()));
    }

    private void attachRefreshCookie(HttpServletResponse res, String token) {
        ResponseCookie cookie = ResponseCookie.from(properties.cookie().refreshName(), token)
                .httpOnly(true)
                .secure(properties.cookie().secure())
                .sameSite(properties.cookie().sameSite())
                .path("/api/v1/auth")
                .maxAge(properties.jwt().refreshTtlSeconds())
                .build();
        res.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearRefreshCookie(HttpServletResponse res) {
        ResponseCookie cookie = ResponseCookie.from(properties.cookie().refreshName(), "")
                .httpOnly(true)
                .secure(properties.cookie().secure())
                .sameSite(properties.cookie().sameSite())
                .path("/api/v1/auth")
                .maxAge(0)
                .build();
        res.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String readCookie(HttpServletRequest req, String name) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) return null;
        return Arrays.stream(cookies).filter(c -> name.equals(c.getName())).map(Cookie::getValue).findFirst().orElse(null);
    }

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(min = 2, max = 120) String displayName,
            boolean adultConfirmed,
            UUID districtId,
            Boolean registerAsVenueOwner,
            String clientType
    ) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password, String clientType) {}
    public record RefreshRequest(String refreshToken, String clientType) {}
    public record RecoveryRequest(@NotBlank @Email String email) {}
    public record RecoveryConfirmRequest(@NotBlank String token, @NotBlank @Size(min = 8, max = 128) String newPassword) {}
    public record MeResponse(UUID userId, String publicPlayerId, String email, String displayName, Set<String> roles) {}
    public record AuthResponse(String accessToken, long expiresInSeconds, String refreshToken, MeResponse user) {}
}
