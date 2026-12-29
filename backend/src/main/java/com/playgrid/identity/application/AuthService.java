package com.playgrid.identity.application;

import com.playgrid.identity.domain.PasswordRecoveryToken;
import com.playgrid.identity.domain.PlayerProfile;
import com.playgrid.identity.domain.RefreshToken;
import com.playgrid.identity.domain.UserAccount;
import com.playgrid.identity.domain.UserRoleEntity;
import com.playgrid.identity.persistence.PasswordRecoveryTokenRepository;
import com.playgrid.identity.persistence.PlayerProfileRepository;
import com.playgrid.identity.persistence.RefreshTokenRepository;
import com.playgrid.identity.persistence.UserAccountRepository;
import com.playgrid.identity.persistence.UserRoleRepository;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.config.PlayGridProperties;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.AuthPrincipal;
import com.playgrid.shared.security.JwtTokenService;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.sport.persistence.DistrictRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Set<String> SELF_ASSIGNABLE_ROLES = Set.of("PLAYER", "VENUE_OWNER");

    private final UserAccountRepository userRepo;
    private final UserRoleRepository roleRepo;
    private final RefreshTokenRepository refreshRepo;
    private final PasswordRecoveryTokenRepository recoveryRepo;
    private final PlayerProfileRepository profileRepo;
    private final DistrictRepository districtRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtService;
    private final PlayGridProperties properties;
    private final AuditService auditService;
    private final Clock clock;

    public AuthService(UserAccountRepository userRepo, UserRoleRepository roleRepo,
                       RefreshTokenRepository refreshRepo, PasswordRecoveryTokenRepository recoveryRepo,
                       PlayerProfileRepository profileRepo, DistrictRepository districtRepo,
                       PasswordEncoder passwordEncoder, JwtTokenService jwtService,
                       PlayGridProperties properties, AuditService auditService, Clock clock) {
        this.userRepo = userRepo;
        this.roleRepo = roleRepo;
        this.refreshRepo = refreshRepo;
        this.recoveryRepo = recoveryRepo;
        this.profileRepo = profileRepo;
        this.districtRepo = districtRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.properties = properties;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public AuthResult register(String emailRaw, String password, String displayName, boolean adultConfirmed,
                               UUID districtId, boolean registerAsVenueOwner, String clientType) {
        if (!adultConfirmed) {
            throw ApiException.badRequest("ADULT_REQUIRED", "PlayGrid pilot is open to adult accounts only (18+)");
        }
        String email = normalizeEmail(emailRaw);
        if (userRepo.existsByEmail(email)) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists");
        }
        Instant now = clock.instant();
        UUID userId = UUID.randomUUID();
        String pid = HashUtils.shortCode("PG-P");
        UserAccount user = new UserAccount(userId, pid, email, passwordEncoder.encode(password), displayName.trim(), true, now);
        userRepo.save(user);

        Set<String> roles = new LinkedHashSet<>();
        roles.add("PLAYER");
        roleRepo.save(new UserRoleEntity(userId, "PLAYER", now));
        if (registerAsVenueOwner) {
            roles.add("VENUE_OWNER");
            roleRepo.save(new UserRoleEntity(userId, "VENUE_OWNER", now));
        }

        UUID resolvedDistrict = districtId;
        if (resolvedDistrict == null) {
            resolvedDistrict = districtRepo.findByCode("COIMBATORE").map(d -> d.getId()).orElse(null);
        }
        profileRepo.save(new PlayerProfile(userId, resolvedDistrict, now));

        auditService.record(userId, "USER_REGISTERED", "USER", userId, Map.of("roles", roles));
        return issueSession(user, roles, UUID.randomUUID(), sanitizeClient(clientType), now);
    }

    @Transactional
    public AuthResult login(String emailRaw, String password, String clientType) {
        String email = normalizeEmail(emailRaw);
        UserAccount user = userRepo.findByEmail(email)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password"));
        if (!user.isEnabled() || profileRepo.findById(user.getId()).map(PlayerProfile::isBetaBot).orElse(false) || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password");
        }
        Set<String> roles = loadRoles(user.getId());
        Instant now = clock.instant();
        auditService.record(user.getId(), "USER_LOGIN", "USER", user.getId(), Map.of("clientType", sanitizeClient(clientType)));
        return issueSession(user, roles, UUID.randomUUID(), sanitizeClient(clientType), now);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String rawRefreshToken, String clientType) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw ApiException.unauthorized("MISSING_REFRESH_TOKEN", "Refresh token required");
        }
        Instant now = clock.instant();
        String hash = HashUtils.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshRepo.findByTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token is invalid or expired"));
        if (!existing.isActive(now)) {
            // Reuse detection: revoke whole family if an already-revoked token is replayed
            if (existing.getRevokedAt() != null) {
                refreshRepo.revokeFamily(existing.getFamilyId(), now);
                auditService.record(existing.getUserId(), "REFRESH_TOKEN_REUSE_DETECTED", "USER", existing.getUserId(),
                        Map.of("familyId", existing.getFamilyId().toString()));
            }
            throw ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token is invalid or expired");
        }
        UserAccount user = userRepo.findById(existing.getUserId())
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN", "User no longer exists"));
        if (!user.isEnabled() || profileRepo.findById(user.getId()).map(PlayerProfile::isBetaBot).orElse(false)) {
            refreshRepo.revokeFamily(existing.getFamilyId(), now);
            throw ApiException.forbidden("ACCOUNT_SUSPENDED", "Account is disabled");
        }
        Set<String> roles = loadRoles(user.getId());
        AuthResult next = issueSession(user, roles, existing.getFamilyId(), sanitizeClient(clientType), now);
        existing.revoke(now, next.refreshTokenEntityId());
        refreshRepo.save(existing);
        return next;
    }

    @Transactional
    public void logout(String rawRefreshToken, UUID userId) {
        Instant now = clock.instant();
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshRepo.findByTokenHash(HashUtils.sha256Hex(rawRefreshToken))
                    .ifPresent(rt -> refreshRepo.revokeFamily(rt.getFamilyId(), now));
        } else if (userId != null) {
            refreshRepo.revokeAllForUser(userId, now);
        }
        if (userId != null) {
            auditService.record(userId, "USER_LOGOUT", "USER", userId, Map.of());
        }
    }

    @Transactional
    public String requestRecovery(String emailRaw) {
        String email = normalizeEmail(emailRaw);
        UserAccount user = userRepo.findByEmail(email).orElse(null);
        if (user == null) {
            return null; // Do not reveal account existence
        }
        Instant now = clock.instant();
        String raw = HashUtils.randomToken(24);
        recoveryRepo.save(new PasswordRecoveryToken(user.getId(), HashUtils.sha256Hex(raw), now.plusSeconds(1800), now));
        if (properties.recovery().devLogEnabled()) {
            // Dev-only adapter: never enabled in prod profile
            log.info("[DEV_RECOVERY_ADAPTER] Password recovery issued for user={} (token logged in dev profile only)", user.getPublicPlayerId());
            return raw;
        }
        return null;
    }

    @Transactional
    public void confirmRecovery(String rawToken, String newPassword) {
        Instant now = clock.instant();
        PasswordRecoveryToken rec = recoveryRepo.findByTokenHash(HashUtils.sha256Hex(rawToken))
                .orElseThrow(() -> ApiException.badRequest("INVALID_RECOVERY_TOKEN", "Recovery token is invalid or expired"));
        if (rec.getUsedAt() != null || !rec.getExpiresAt().isAfter(now)) {
            throw ApiException.badRequest("INVALID_RECOVERY_TOKEN", "Recovery token is invalid or expired");
        }
        UserAccount user = userRepo.findById(rec.getUserId())
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        user.setPasswordHash(passwordEncoder.encode(newPassword), now);
        userRepo.save(user);
        rec.markUsed(now);
        recoveryRepo.save(rec);
        refreshRepo.revokeAllForUser(user.getId(), now);
        auditService.record(user.getId(), "PASSWORD_RESET", "USER", user.getId(), Map.of());
    }

    @Transactional
    public void grantRoleInternal(UUID userId, String role, UUID actorId) {
        if (!roleRepo.existsByUserIdAndRole(userId, role)) {
            roleRepo.save(new UserRoleEntity(userId, role, clock.instant()));
            auditService.record(actorId, "ROLE_GRANTED", "USER", userId, Map.of("role", role));
        }
    }

    public void checkSelfAssignable(String role) {
        if (!SELF_ASSIGNABLE_ROLES.contains(role)) {
            throw ApiException.forbidden("ROLE_SELF_ASSIGN_FORBIDDEN", "Cannot self-assign role: " + role);
        }
    }

    public Set<String> loadRoles(UUID userId) {
        return roleRepo.findByUserId(userId).stream()
                .map(UserRoleEntity::getRole)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public UserAccount requireUser(UUID userId) {
        return userRepo.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
    }

    private AuthResult issueSession(UserAccount user, Set<String> roles, UUID familyId, String clientType, Instant now) {
        AuthPrincipal principal = new AuthPrincipal(user.getId(), user.getEmail(), user.getPublicPlayerId(), user.getDisplayName(), roles);
        String accessToken = jwtService.createAccessToken(principal);
        String rawRefresh = HashUtils.randomToken(32);
        Instant refreshExp = now.plusSeconds(properties.jwt().refreshTtlSeconds());
        RefreshToken rt = new RefreshToken(user.getId(), familyId, HashUtils.sha256Hex(rawRefresh), clientType, refreshExp, now);
        refreshRepo.save(rt);
        return new AuthResult(accessToken, jwtService.getAccessTtlSeconds(), rawRefresh, rt.getId(), principal);
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw ApiException.badRequest("INVALID_EMAIL", "Email is required");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String sanitizeClient(String clientType) {
        return "MOBILE".equalsIgnoreCase(clientType) ? "MOBILE" : "WEB";
    }

    public record AuthResult(String accessToken, long expiresInSeconds, String refreshToken, UUID refreshTokenEntityId, AuthPrincipal principal) {}
}
