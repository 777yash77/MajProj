package com.playgrid.identity.api;

import com.playgrid.identity.domain.ContentReport;
import com.playgrid.identity.domain.PlayerProfile;
import com.playgrid.identity.domain.UserAccount;
import com.playgrid.identity.domain.UserBlock;
import com.playgrid.identity.persistence.ContentReportRepository;
import com.playgrid.identity.persistence.PlayerProfileRepository;
import com.playgrid.identity.persistence.UserAccountRepository;
import com.playgrid.identity.persistence.UserBlockRepository;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PlayerController {
    private final UserAccountRepository userRepo;
    private final PlayerProfileRepository profileRepo;
    private final UserBlockRepository blockRepo;
    private final ContentReportRepository reportRepo;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Clock clock;

    public PlayerController(UserAccountRepository userRepo, PlayerProfileRepository profileRepo,
                            UserBlockRepository blockRepo, ContentReportRepository reportRepo,
                            JdbcTemplate jdbc, AuditService audit, Clock clock) {
        this.userRepo = userRepo;
        this.profileRepo = profileRepo;
        this.blockRepo = blockRepo;
        this.reportRepo = reportRepo;
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
    }

    @GetMapping("/players")
    public PageResponse<PublicPlayerDto> search(
            @RequestParam(required = false) UUID districtId,
            @RequestParam(defaultValue = "false") boolean recruitmentOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Page<PlayerProfile> p = profileRepo.search(districtId, recruitmentOnly, PageRequest.of(page, Math.min(size, 50)));
        return PageResponse.from(p.map(this::toPublicDto));
    }

    @GetMapping("/players/{userId}")
    public PublicPlayerDto getProfile(@PathVariable UUID userId) {
        PlayerProfile profile = profileRepo.findById(userId)
                .orElseThrow(() -> ApiException.notFound("PLAYER_NOT_FOUND", "Player profile not found"));
        return toPublicDto(profile);
    }

    @PutMapping("/me/profile")
    @Transactional
    public PublicPlayerDto updateMyProfile(@Valid @RequestBody UpdateProfileRequest req) {
        var me = CurrentUser.require();
        UserAccount user = userRepo.findById(me.userId())
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (req.displayName() != null && !req.displayName().isBlank()) {
            user.setDisplayName(req.displayName().trim(), clock.instant());
            userRepo.save(user);
        }
        PlayerProfile profile = profileRepo.findById(me.userId())
                .orElseGet(() -> new PlayerProfile(me.userId(), req.districtId(), clock.instant()));
        profile.update(req.bio(), req.districtId(), req.sportsCsv(), req.positionsCsv(), req.experienceBand(),
                req.availabilityNote(), req.recruitmentOpen(), req.showStatsPublic(), req.allowDirectChat(),
                req.searchOptInArea(), req.avatarUrl(), clock.instant());
        profileRepo.save(profile);
        return toPublicDto(profile);
    }

    @GetMapping("/me/blocks")
    public List<BlockDto> myBlocks() {
        var me = CurrentUser.require();
        return blockRepo.findByBlockerId(me.userId()).stream()
                .map(b -> new BlockDto(b.getBlockedId(), b.getReason(), b.getCreatedAt().toString()))
                .toList();
    }

    @PostMapping("/me/blocks")
    @Transactional
    public BlockDto blockUser(@Valid @RequestBody BlockRequest req) {
        var me = CurrentUser.require();
        if (me.userId().equals(req.blockedUserId())) {
            throw ApiException.badRequest("SELF_BLOCK", "Cannot block yourself");
        }
        UserBlock existing = blockRepo.findByBlockerIdAndBlockedId(me.userId(), req.blockedUserId()).orElse(null);
        if (existing != null) {
            return new BlockDto(existing.getBlockedId(), existing.getReason(), existing.getCreatedAt().toString());
        }
        UserBlock saved = blockRepo.save(new UserBlock(me.userId(), req.blockedUserId(), req.reason(), clock.instant()));
        audit.record(me.userId(), "USER_BLOCKED", "USER", req.blockedUserId(), Map.of());
        return new BlockDto(saved.getBlockedId(), saved.getReason(), saved.getCreatedAt().toString());
    }

    @DeleteMapping("/me/blocks/{blockedUserId}")
    @Transactional
    public Map<String, String> unblock(@PathVariable UUID blockedUserId) {
        var me = CurrentUser.require();
        blockRepo.findByBlockerIdAndBlockedId(me.userId(), blockedUserId).ifPresent(blockRepo::delete);
        return Map.of("status", "unblocked");
    }

    @PostMapping("/reports")
    @Transactional
    public Map<String, Object> submitReport(@Valid @RequestBody ReportRequest req) {
        var me = CurrentUser.require();
        ContentReport report = reportRepo.save(new ContentReport(
                me.userId(), req.targetType().toUpperCase(), req.targetId(),
                req.reasonCode().toUpperCase(), req.details(), clock.instant()
        ));
        audit.record(me.userId(), "CONTENT_REPORTED", report.getTargetType(), report.getTargetId(),
                Map.of("reportId", report.getId().toString(), "reasonCode", report.getReasonCode()));
        return Map.of("id", report.getId(), "status", report.getStatus());
    }

    private PublicPlayerDto toPublicDto(PlayerProfile p) {
        UserAccount u = userRepo.findById(p.getUserId()).orElse(null);
        if (u == null) {
            return null;
        }
        PlayerStatsDto stats = null;
        if (p.isShowStatsPublic()) {
            var rows = jdbc.query(
                    "SELECT appearances, guest_appearances, wins, draws, losses, win_rate_pct FROM verified_player_stats WHERE user_id = ?",
                    (rs, i) -> new PlayerStatsDto(rs.getInt("appearances"), rs.getInt("guest_appearances"),
                            rs.getInt("wins"), rs.getInt("draws"), rs.getInt("losses"), rs.getDouble("win_rate_pct")),
                    p.getUserId()
            );
            stats = rows.isEmpty() ? new PlayerStatsDto(0, 0, 0, 0, 0, 0.0) : rows.get(0);
        }
        List<String> teams = jdbc.queryForList(
                "SELECT t.name FROM team_memberships m JOIN teams t ON t.id = m.team_id WHERE m.user_id = ? AND m.status = 'ACTIVE' AND m.is_permanent = TRUE ORDER BY t.name",
                String.class, p.getUserId()
        );
        // Never expose email, phone, private home location, or exact search position on public profiles.
        return new PublicPlayerDto(
                u.getId(), u.getPublicPlayerId(), u.getDisplayName(), p.getAvatarUrl(), p.getBio(),
                p.getDistrictId(), p.getSportsCsv(), p.getPositionsCsv(), p.getExperienceBand(),
                p.getAvailabilityNote(), p.isRecruitmentOpen(), p.isAllowDirectChat(), stats, teams
        );
    }

    public record PlayerStatsDto(int appearances, int guestAppearances, int wins, int draws, int losses, double winRatePct) {}
    public record PublicPlayerDto(
            UUID userId, String publicPlayerId, String displayName, String avatarUrl, String bio,
            UUID districtId, String sportsCsv, String positionsCsv, String experienceBand,
            String availabilityNote, boolean recruitmentOpen, boolean allowDirectChat,
            PlayerStatsDto stats, List<String> activeTeams
    ) {}
    public record UpdateProfileRequest(
            String displayName, String bio, UUID districtId, String sportsCsv, String positionsCsv,
            String experienceBand, String availabilityNote, Boolean recruitmentOpen,
            Boolean showStatsPublic, Boolean allowDirectChat, String searchOptInArea, String avatarUrl
    ) {}
    public record BlockRequest(@NotNull UUID blockedUserId, String reason) {}
    public record BlockDto(UUID blockedUserId, String reason, String createdAt) {}
    public record ReportRequest(@NotBlank String targetType, @NotNull UUID targetId, @NotBlank String reasonCode, String details) {}
}
