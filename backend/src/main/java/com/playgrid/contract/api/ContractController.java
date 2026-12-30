package com.playgrid.contract.api;

import com.playgrid.booking.application.BookingService;
import com.playgrid.notification.application.NotificationService;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.shared.util.JsonUtils;
import com.playgrid.shared.util.MoneyUtils;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.team.application.TeamService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * PlayGrid 3.0 Open Contract Marketplace.
 * Supports single-match, multi-match, recurring friendly, competitive series, individual sport,
 * venue-first, and opponent-first agreements with immutable version snapshots, counteroffers,
 * explicit dual acceptance, independent fixtures, and disputed/evidence-backed no-show records.
 * Product acknowledgements are NOT legally certified e-signatures and do not hold funds.
 */
@RestController
@RequestMapping("/api/v1/contracts")
public class ContractController {
    private static final Set<String> CONTRACT_TYPES = Set.of(
            "SINGLE_MATCH", "MULTI_MATCH", "RECURRING_FRIENDLY", "COMPETITIVE_SERIES",
            "INDIVIDUAL_SPORT", "VENUE_FIRST", "OPPONENT_FIRST");
    private static final Set<String> INTENTS = Set.of("FRIENDLY", "COMPETITIVE", "PRACTICE");
    private static final Set<String> SPLIT_MODES = Set.of("EQUAL", "ORGANIZER_PAYS", "OPPONENT_PAYS", "CUSTOM", "PER_MATCH");
    private static final Set<String> ALLOWED_FIXTURE_STATUSES = Set.of("SCHEDULED", "COMPLETED", "CANCELLED", "DISPUTED");

    private final JdbcTemplate jdbc;
    private final TeamService teamService;
    private final BookingService bookingService;
    private final SportFormatRepository formatRepo;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Clock clock;
    private final com.playgrid.match.application.FixtureSchedule schedule;

    public ContractController(com.playgrid.match.application.FixtureSchedule schedule, JdbcTemplate jdbc, TeamService teamService, BookingService bookingService,
                              SportFormatRepository formatRepo, NotificationService notifications,
                              AuditService audit, Clock clock) {
        this.jdbc = jdbc;
        this.teamService = teamService;
        this.bookingService = bookingService;
        this.formatRepo = formatRepo;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
        this.schedule = schedule;
    }

    @GetMapping
    public List<Map<String, Object>> discover(
            @RequestParam(required = false) String sportCode,
            @RequestParam(required = false) UUID districtId,
            @RequestParam(required = false) String contractType,
            @RequestParam(required = false) String intent,
            @RequestParam(required = false) Boolean venueConfirmed,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long maxSharePaise,
            @RequestParam(required = false) Integer matchCount,
            @RequestParam(defaultValue = "false") boolean mineOnly
    ) {
        UUID viewer = CurrentUser.getOptional().map(p -> p.userId()).orElse(null);
        if (mineOnly && viewer == null) {
            throw ApiException.unauthorized("AUTH_REQUIRED", "Sign in to view your contracts.");
        }
        StringBuilder sql = new StringBuilder("""
                SELECT c.*, ou.display_name AS org_user_name, ot.name AS org_team_name, ot.public_team_id AS org_team_code,
                       opu.display_name AS opp_user_name, opt.name AS opp_team_name, opt.public_team_id AS opp_team_code,
                       v.name AS venue_name, d.name AS district_name,
                       (SELECT COUNT(*) FROM contract_applications a WHERE a.contract_id = c.id AND a.status IN ('PENDING','NEGOTIATING')) AS app_count
                FROM open_contracts c
                JOIN users ou ON ou.id = c.organizer_user_id
                LEFT JOIN teams ot ON ot.id = c.organizer_team_id
                LEFT JOIN users opu ON opu.id = c.opponent_user_id
                LEFT JOIN teams opt ON opt.id = c.opponent_team_id
                LEFT JOIN venues v ON v.id = c.venue_id
                LEFT JOIN districts d ON d.id = c.district_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (mineOnly) {
            sql.append("""
                     AND (c.organizer_user_id = ? OR c.opponent_user_id = ?
                       OR c.organizer_team_id IN (SELECT team_id FROM team_memberships WHERE user_id = ? AND status = 'ACTIVE')
                       OR c.opponent_team_id IN (SELECT team_id FROM team_memberships WHERE user_id = ? AND status = 'ACTIVE')
                       OR EXISTS (SELECT 1 FROM contract_applications ca WHERE ca.contract_id = c.id AND ca.applicant_user_id = ?))
                    """);
            params.add(viewer); params.add(viewer); params.add(viewer); params.add(viewer); params.add(viewer);
        } else if (status == null || status.isBlank()) {
            sql.append(" AND c.status IN ('OPEN','NEGOTIATING','AWAITING_ACCEPTANCE','CONFIRMED','ACTIVE')");
        }
        if (!mineOnly) sql.append(" AND c.status<>'DRAFT' AND (c.status NOT IN ('OPEN','NEGOTIATING','AWAITING_ACCEPTANCE','AWAITING_VENUE_CONFIRMATION') OR c.expires_at IS NULL OR c.expires_at>UTC_TIMESTAMP(6))");
        if (status != null && !status.isBlank()) {
            sql.append(" AND c.status = ?");
            params.add(status.trim().toUpperCase());
        }
        if (sportCode != null && !sportCode.isBlank()) {
            sql.append(" AND c.sport_code = ?");
            params.add(sportCode.trim().toUpperCase());
        }
        if (districtId != null) {
            sql.append(" AND c.district_id = ?");
            params.add(districtId);
        }
        if (contractType != null && !contractType.isBlank()) {
            sql.append(" AND c.contract_type = ?");
            params.add(contractType.trim().toUpperCase());
        }
        if (intent != null && !intent.isBlank()) {
            sql.append(" AND c.intent = ?");
            params.add(intent.trim().toUpperCase());
        }
        if (venueConfirmed != null) {
            sql.append(" AND c.venue_confirmed = ?");
            params.add(venueConfirmed);
        }
        if (maxSharePaise != null && maxSharePaise >= 0) {
            sql.append(" AND c.opponent_share_paise <= ?");
            params.add(maxSharePaise);
        }
        if (matchCount != null && matchCount >= 1) {
            sql.append(" AND c.match_count = ?");
            params.add(matchCount);
        }
        sql.append(" ORDER BY c.updated_at DESC, c.created_at DESC LIMIT 60");
        return jdbc.query(sql.toString(), (r, i) -> summaryRow(r), params.toArray());
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable UUID id) {
        UUID viewer = CurrentUser.getOptional().map(p -> p.userId()).orElse(null);
        var list = jdbc.query("""
                SELECT c.*, ou.display_name AS org_user_name, ot.name AS org_team_name, ot.public_team_id AS org_team_code,
                       opu.display_name AS opp_user_name, opt.name AS opp_team_name, opt.public_team_id AS opp_team_code,
                       v.name AS venue_name, d.name AS district_name,
                       (SELECT COUNT(*) FROM contract_applications a WHERE a.contract_id = c.id AND a.status IN ('PENDING','NEGOTIATING')) AS app_count
                FROM open_contracts c
                JOIN users ou ON ou.id = c.organizer_user_id
                LEFT JOIN teams ot ON ot.id = c.organizer_team_id
                LEFT JOIN users opu ON opu.id = c.opponent_user_id
                LEFT JOIN teams opt ON opt.id = c.opponent_team_id
                LEFT JOIN venues v ON v.id = c.venue_id
                LEFT JOIN districts d ON d.id = c.district_id
                WHERE c.id = ?
                """, (r, i) -> summaryRow(r), id);
        if (list.isEmpty()) throw ApiException.notFound("CONTRACT_NOT_FOUND", "Contract not found.");
        Map<String, Object> c = list.get(0);
        UUID orgUserId = (UUID) c.get("organizerUserId");
        UUID orgTeamId = nullableUuid(c.get("organizerTeamId"));
        UUID oppUserId = nullableUuid(c.get("opponentUserId"));
        UUID oppTeamId = nullableUuid(c.get("opponentTeamId"));
        boolean isOrg = viewer != null && represents(viewer,orgUserId,orgTeamId);
        boolean isOpp = viewer != null && represents(viewer,oppUserId,oppTeamId);
        if ("DRAFT".equals(c.get("status")) && !isOrg)
            throw ApiException.notFound("CONTRACT_NOT_FOUND","Contract not available.");
        boolean party=isOrg || isOpp || CurrentUser.getOptional().map(u->u.isModeratorOrAdmin()).orElse(false);
        int currentVersion = (Integer) c.get("currentVersion");

        var versions = jdbc.query("""
                SELECT v.id, v.version_number, v.terms_json, v.change_note, u.display_name AS proposed_by, v.created_at
                FROM contract_versions v JOIN users u ON u.id = v.proposed_by_user_id
                WHERE v.contract_id = ? ORDER BY v.version_number DESC
                """, (r, i) -> Map.<String, Object>of(
                    "id", SqlUuid.get(r, "id"),
                    "versionNumber", r.getInt("version_number"),
                    "termsJson", r.getString("terms_json"),
                    "changeNote", r.getString("change_note"),
                    "proposedBy", r.getString("proposed_by"),
                    "createdAt", r.getTimestamp("created_at").toInstant().toString()), id);

        var acceptances = jdbc.query("""
                SELECT a.version_number, a.side, u.display_name AS actor_name, a.accepted_at
                FROM contract_acceptances a JOIN users u ON u.id = a.actor_user_id
                WHERE a.contract_id = ? ORDER BY a.version_number DESC, a.accepted_at ASC
                """, (r, i) -> Map.<String, Object>of(
                    "versionNumber", r.getInt("version_number"),
                    "side", r.getString("side"),
                    "actorName", r.getString("actor_name"),
                    "acceptedAt", r.getTimestamp("accepted_at").toInstant().toString()), id);

        List<Map<String, Object>> applications = List.of();
        if (viewer != null) {
            String appSql = isOrg
                    ? """
                      SELECT a.*, u.display_name AS applicant_name, t.name AS team_name, t.public_team_id, t.elo_rating, t.reliability_score
                      FROM contract_applications a JOIN users u ON u.id = a.applicant_user_id LEFT JOIN teams t ON t.id = a.applicant_team_id
                      WHERE a.contract_id = ? ORDER BY a.created_at DESC
                      """
                    : """
                      SELECT a.*, u.display_name AS applicant_name, t.name AS team_name, t.public_team_id, t.elo_rating, t.reliability_score
                      FROM contract_applications a JOIN users u ON u.id = a.applicant_user_id LEFT JOIN teams t ON t.id = a.applicant_team_id
                      WHERE a.contract_id = ? AND a.applicant_user_id = ? ORDER BY a.created_at DESC
                      """;
            Object[] args = isOrg ? new Object[]{id} : new Object[]{id, viewer};
            applications = jdbc.query(appSql, (r, i) -> Map.<String, Object>ofEntries(
                    Map.entry("id", SqlUuid.get(r, "id")),
                    Map.entry("applicantUserId", SqlUuid.get(r, "applicant_user_id")),
                    Map.entry("applicantName", r.getString("applicant_name")),
                    Map.entry("applicantTeamId", Objects.toString(r.getString("applicant_team_id"), "")),
                    Map.entry("teamName", Objects.toString(r.getString("team_name"), "")),
                    Map.entry("publicTeamId", Objects.toString(r.getString("public_team_id"), "")),
                    Map.entry("eloRating", r.getObject("elo_rating") == null ? 0 : r.getInt("elo_rating")),
                    Map.entry("reliabilityScore", r.getObject("reliability_score") == null ? 100 : r.getInt("reliability_score")),
                    Map.entry("counterSharePaise", r.getObject("counter_share_paise") == null ? -1L : r.getLong("counter_share_paise")),
                    Map.entry("counterScheduleNote", Objects.toString(r.getString("counter_schedule_note"), "")),
                    Map.entry("message", Objects.toString(r.getString("message"), "")),
                    Map.entry("status", r.getString("status")),
                    Map.entry("createdAt", r.getTimestamp("created_at").toInstant().toString())), args);
        }

        var fixtures = jdbc.query("""
                SELECT cf.*, v.name AS venue_name
                FROM contract_fixtures cf LEFT JOIN venues v ON v.id = cf.venue_id
                WHERE cf.contract_id = ? ORDER BY cf.sequence_no ASC
                """, (r, i) -> Map.<String, Object>ofEntries(
                    Map.entry("id", SqlUuid.get(r, "id")),
                    Map.entry("sequenceNo", r.getInt("sequence_no")),
                    Map.entry("fixtureId", Objects.toString(r.getString("fixture_id"), "")),
                    Map.entry("scheduledStartAt", r.getTimestamp("scheduled_start_at") == null ? "" : r.getTimestamp("scheduled_start_at").toInstant().toString()),
                    Map.entry("scheduledEndAt", r.getTimestamp("scheduled_end_at") == null ? "" : r.getTimestamp("scheduled_end_at").toInstant().toString()),
                    Map.entry("venueName", Objects.toString(r.getString("venue_name"), "")),
                    Map.entry("costPaise", r.getLong("cost_paise")),
                    Map.entry("status", r.getString("status")),
                    Map.entry("notes", Objects.toString(r.getString("notes"), ""))), id);

        var noShows = jdbc.query("""
                SELECT ns.*, t.name AS team_name, u.display_name AS reporter_name
                FROM contract_no_show_records ns
                LEFT JOIN teams t ON t.id = ns.offending_team_id
                JOIN users u ON u.id = ns.reported_by_user_id
                WHERE ns.contract_id = ? ORDER BY ns.created_at DESC
                """, (r, i) -> Map.<String, Object>ofEntries(
                    Map.entry("id", SqlUuid.get(r, "id")),
                    Map.entry("contractFixtureId", SqlUuid.get(r, "contract_fixture_id")),
                    Map.entry("offendingTeamName", Objects.toString(r.getString("team_name"), "")),
                    Map.entry("reporterName", r.getString("reporter_name")),
                    Map.entry("evidenceNote", r.getString("evidence_note")),
                    Map.entry("status", r.getString("status")),
                    Map.entry("resolutionNote", Objects.toString(r.getString("resolution_note"), "")),
                    Map.entry("createdAt", r.getTimestamp("created_at").toInstant().toString())), id);

        boolean orgAccepted = acceptances.stream().anyMatch(a -> currentVersion == (Integer) a.get("versionNumber") && "ORGANIZER".equals(a.get("side")));
        boolean oppAccepted = acceptances.stream().anyMatch(a -> currentVersion == (Integer) a.get("versionNumber") && "OPPONENT".equals(a.get("side")));
        String mySide = isOrg ? "ORGANIZER" : (isOpp ? "OPPONENT" : "VIEWER");
        return Map.<String, Object>ofEntries(
                Map.entry("contract", c),
                Map.entry("versions", party ? versions : List.of()),
                Map.entry("acceptances", party ? acceptances : List.of()),
                Map.entry("applications", applications),
                Map.entry("fixtures", fixtures),
                Map.entry("noShowRecords", party ? noShows : List.of()),
                Map.entry("mySide", mySide),
                Map.entry("organizerAccepted", orgAccepted),
                Map.entry("opponentAccepted", oppAccepted),
                Map.entry("canEdit", isOrg || isOpp),
                Map.entry("disclaimer", "Digital acknowledgements are product records only — not legally certified e-signatures, and PlayGrid does not hold or debit funds."));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateContractRequest req) {
        var me = CurrentUser.require();
        var fmt = formatRepo.findById(req.sportFormatId())
                .orElseThrow(() -> ApiException.notFound("FORMAT_NOT_FOUND", "Sport not found."));
        String sportCode = jdbc.queryForObject("SELECT code FROM sports WHERE id = ?", String.class, fmt.getSportId());
        String type = req.contractType() == null ? "SINGLE_MATCH" : req.contractType().trim().toUpperCase();
        if (!CONTRACT_TYPES.contains(type)) throw ApiException.badRequest("INVALID_CONTRACT_TYPE", "Unsupported contract type.");
        String intent = req.intent() == null ? "FRIENDLY" : req.intent().trim().toUpperCase();
        if (!INTENTS.contains(intent)) throw ApiException.badRequest("INVALID_INTENT", "Intent must be FRIENDLY, COMPETITIVE, or PRACTICE.");
        String splitMode = req.splitMode() == null ? "EQUAL" : req.splitMode().trim().toUpperCase();
        if (!SPLIT_MODES.contains(splitMode)) throw ApiException.badRequest("INVALID_SPLIT_MODE", "Unsupported payment split mode.");
        int matchCount = req.matchCount() == null ? 1 : req.matchCount();
        if (matchCount < 1 || matchCount > 12) throw ApiException.badRequest("INVALID_MATCH_COUNT", "Match count must be between 1 and 12.");
        int playersPerSide = req.playersPerSide() == null ? Math.max(fmt.isTeamBased() ? 2 : 1, fmt.getTeamSize()) : req.playersPerSide();
        if (fmt.isTeamBased() && playersPerSide < 2) {
            throw ApiException.badRequest("INVALID_MATCH_FORMAT", "Team sports require at least 2 players per side. Use an individual sport contract for 1v1.");
        }
        if (playersPerSide < 1 || playersPerSide > 30) throw ApiException.badRequest("INVALID_SIDE_SIZE", "Players per side must be between 1 and 30.");
        int subs = req.substitutesPerSide() == null ? 0 : Math.max(0, Math.min(20, req.substitutesPerSide()));
        int duration = req.durationMin() == null ? fmt.getExpectedDurationMin() : Math.max(15, Math.min(360, req.durationMin()));

        UUID organizerTeamId = req.organizerTeamId();
        if (fmt.isTeamBased() && !"INDIVIDUAL_SPORT".equals(type) && organizerTeamId == null) {
            throw ApiException.badRequest("TEAM_REQUIRED", "Select your team to publish a team-sport contract.");
        }
        if (fmt.isTeamBased() && (req.playersPerSide()==null || organizerTeamId==null)
                || !fmt.isTeamBased() && (organizerTeamId!=null || playersPerSide!=fmt.getTeamSize()))
            throw ApiException.badRequest("INVALID_SIDES","Specify a team size or the correct court format.");
        if (organizerTeamId != null) {
            if (!fmt.getId().equals(teamService.requireTeam(organizerTeamId).getSportFormatId()))
                throw ApiException.badRequest("SPORT_MISMATCH","Choose a team for this sport.");
            teamService.requireOfficialRepresentative(teamService.requireTeam(organizerTeamId), me.userId());
        }

        UUID venueId = req.venueId();
        boolean venueConfirmed = false;
        long totalPaise = Math.max(0L, req.estimatedTotalPaise());
        if (req.bookingId() != null) {
            var booking = bookingService.requireBooking(req.bookingId());
            if (!booking.getBookedByUserId().equals(me.userId())
                    && (organizerTeamId == null || !teamService.isOfficialRepresentative(organizerTeamId, booking.getBookedByUserId()))) {
                throw ApiException.forbidden("BOOKING_NOT_OWNED", "Booking does not belong to you or your team.");
            }
            if (!"CONFIRMED".equals(booking.getBookingStatus())) {
                throw ApiException.conflict("BOOKING_NOT_CONFIRMED", "Only a confirmed venue booking can back a venue-first contract.");
            }
            schedule.validateBooking(booking.getId(),fmt.getId(),2*(playersPerSide+subs));
            if (booking.getTeamId()!=null && !booking.getTeamId().equals(organizerTeamId))
                throw ApiException.forbidden("BOOKING_TEAM","Choose your team's own booking.");
            duration=Math.toIntExact(java.time.Duration.between(booking.getStartAt(),booking.getEndAt()).toMinutes());
            venueId = booking.getVenueId();
            venueConfirmed = true;
            if (matchCount==1 || totalPaise == 0L) totalPaise = booking.getQuotedTotalPaise();
        }
        long[] shares = computeShares(totalPaise, splitMode, req.organizerSharePaise(), req.opponentSharePaise());
        if (shares[0] + shares[1] > totalPaise && totalPaise > 0) {
            throw ApiException.badRequest("INVALID_SPLIT", "Combined shares cannot exceed total estimated cost.");
        }

        String status = Boolean.TRUE.equals(req.saveAsDraft()) ? "DRAFT" : "OPEN";
        Instant now = clock.instant();
        Instant expiresAt = req.expiresAt() != null && !req.expiresAt().isBlank()
                ? parseInstant(req.expiresAt(), "expiresAt")
                : now.plusSeconds(14 * 86400L);
        if (!expiresAt.isAfter(now)) {
            throw ApiException.badRequest("INVALID_EXPIRY", "Contract expiration must be in the future.");
        }
        UUID id = UUID.randomUUID();
        String ref = HashUtils.shortCode("PG-K");
        LocalDate startDate = req.startDate() != null && !req.startDate().isBlank() ? parseDate(req.startDate(), "startDate") : null;
        LocalDate endDate = req.endDate() != null && !req.endDate().isBlank() ? parseDate(req.endDate(), "endDate") : null;
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw ApiException.badRequest("INVALID_DATE_RANGE", "End date cannot be earlier than start date.");
        }
        String schedMode = req.scheduleMode() != null && "FLEXIBLE".equalsIgnoreCase(req.scheduleMode()) ? "FLEXIBLE" : "EXACT";

        jdbc.update("""
                INSERT INTO open_contracts (
                    id, contract_ref, organizer_user_id, organizer_team_id, sport_code, sport_format_id,
                    contract_type, intent, title, summary, match_count, players_per_side, substitutes_per_side,
                    duration_min, scoring_format, rules_text, equipment_notes, district_id, area_label,
                    venue_id, booking_id, venue_confirmed, schedule_mode, start_date, end_date,
                    preferred_time_label, recurrence_rule, estimated_total_paise, split_mode,
                    organizer_share_paise, opponent_share_paise, payment_deadline_note,
                    cancellation_policy, rescheduling_policy, replacement_policy,
                    no_show_policy_enabled, no_show_strike_threshold, no_show_penalty_note,
                    skill_preference, status, current_version, expires_at, created_at, updated_at
                ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,1,?,?,?)
                """, id, ref, me.userId(), organizerTeamId, sportCode, fmt.getId(),
                type, intent, req.title().trim(), blankToNull(req.summary()), matchCount, playersPerSide, subs,
                duration, blankToNull(req.scoringFormat()), blankToNull(req.rulesText()), blankToNull(req.equipmentNotes()),
                req.districtId(), blankToNull(req.areaLabel()), venueId, req.bookingId(), venueConfirmed,
                schedMode, startDate, endDate, blankToNull(req.preferredTimeLabel()), blankToNull(req.recurrenceRule()),
                totalPaise, splitMode, shares[0], shares[1], blankToNull(req.paymentDeadlineNote()),
                req.cancellationPolicy() != null && !req.cancellationPolicy().isBlank() ? req.cancellationPolicy().trim() : "24h prior notice or weather closure allows penalty-free reschedule.",
                req.reschedulingPolicy() != null && !req.reschedulingPolicy().isBlank() ? req.reschedulingPolicy().trim() : "Rescheduling requires mutual consent from both sides.",
                req.replacementPolicy() != null && !req.replacementPolicy().isBlank() ? req.replacementPolicy().trim() : "Approved substitutes must verify attendance independently.",
                Boolean.TRUE.equals(req.noShowPolicyEnabled()),
                req.noShowStrikeThreshold() != null ? Math.max(1, Math.min(5, req.noShowStrikeThreshold())) : 2,
                blankToNull(req.noShowPenaltyNote()),
                req.skillPreference() != null && !req.skillPreference().isBlank() ? req.skillPreference().trim().toUpperCase() : "ANY",
                status, java.sql.Timestamp.from(expiresAt), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));

        String termsSnapshot = JsonUtils.toJson(Map.ofEntries(
                Map.entry("bookingId", Objects.toString(req.bookingId(),"")),
                Map.entry("venueId", Objects.toString(venueId,"")),
                Map.entry("rules", Objects.toString(req.rulesText(),"")),
                Map.entry("title", req.title().trim()),
                Map.entry("contractType", type),
                Map.entry("intent", intent),
                Map.entry("matchCount", matchCount),
                Map.entry("playersPerSide", playersPerSide),
                Map.entry("substitutesPerSide", subs),
                Map.entry("durationMin", duration),
                Map.entry("estimatedTotalPaise", totalPaise),
                Map.entry("splitMode", splitMode),
                Map.entry("organizerSharePaise", shares[0]),
                Map.entry("opponentSharePaise", shares[1]),
                Map.entry("noShowPolicyEnabled", Boolean.TRUE.equals(req.noShowPolicyEnabled()))));
        jdbc.update("""
                INSERT INTO contract_versions (id, contract_id, version_number, terms_json, change_note, proposed_by_user_id, created_at)
                VALUES (?, ?, 1, ?, 'Initial proposal', ?, ?)
                """, UUID.randomUUID(), id, termsSnapshot, me.userId(), java.sql.Timestamp.from(now));

        // Provision independent fixture slots using exact integer-paise splitting.
        List<Long> perMatch = MoneyUtils.splitEqualPaise(totalPaise, matchCount);
        for (int idx = 0; idx < matchCount; idx++) {
            jdbc.update("""
                    INSERT INTO contract_fixtures (id, contract_id, sequence_no, venue_id, cost_paise, status, notes)
                    VALUES (?, ?, ?, ?, ?, 'PENDING', ?)
                    """, UUID.randomUUID(), id, idx + 1, venueId, perMatch.get(idx),
                    idx == 0 && venueConfirmed ? "Linked to confirmed booking" : "Schedule to be finalized mutually");
        }
        if (venueConfirmed) assignSlot(id,req.bookingId());
        audit.record(me.userId(), "CONTRACT_CREATED", "CONTRACT", id, venueId, organizerTeamId,
                Map.of("ref", ref, "type", type, "matchCount", matchCount));
        return ResponseEntity.status(HttpStatus.CREATED).body(detail(id));
    }

    @PostMapping("/{id}/publish")
    @Transactional
    public Map<String, Object> publish(@PathVariable UUID id) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        requireOrganizer(c, me.userId());
        if (!"DRAFT".equals(c.status)) throw ApiException.conflict("INVALID_STATE", "Only draft contracts can be published.");
        jdbc.update("UPDATE open_contracts SET status='OPEN', updated_at=? WHERE id=?", java.sql.Timestamp.from(clock.instant()), id);
        return detail(id);
    }

    @PostMapping("/{id}/applications")
    @Transactional
    public ResponseEntity<Map<String, Object>> apply(@PathVariable UUID id, @RequestBody(required = false) ApplyContractRequest req) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        if (!Set.of("OPEN", "NEGOTIATING").contains(c.status)) {
            throw ApiException.conflict("CONTRACT_NOT_OPEN", "This contract is no longer accepting applications.");
        }
        if (c.expiresAt != null && !c.expiresAt.isAfter(clock.instant())) {
            throw ApiException.conflict("CONTRACT_EXPIRED", "This contract has expired and can no longer accept applications.");
        }
        if (me.userId().equals(c.orgUserId)) {
            throw ApiException.badRequest("SELF_APPLICATION", "You cannot apply to your own contract.");
        }
        UUID applicantTeamId = req != null ? req.applicantTeamId() : null;
        if (c.orgTeamId != null && applicantTeamId == null) {
            throw ApiException.badRequest("TEAM_REQUIRED", "Select your team to apply to this team contract.");
        }
        if (applicantTeamId != null) {
            if (c.orgTeamId==null || !c.format.equals(teamService.requireTeam(applicantTeamId).getSportFormatId()))
                throw ApiException.badRequest("SPORT_MISMATCH","Both teams must play the contract sport.");
            if (applicantTeamId.equals(c.orgTeamId)) {
                throw ApiException.badRequest("SELF_APPLICATION", "Your team cannot apply to its own contract.");
            }
            teamService.requireOfficialRepresentative(teamService.requireTeam(applicantTeamId), me.userId());
            requireSeparateTeams(c.orgTeamId, applicantTeamId);
        }
        Integer dup = jdbc.queryForObject("""
                SELECT COUNT(*) FROM contract_applications
                WHERE contract_id = ? AND applicant_user_id = ? AND status IN ('PENDING','NEGOTIATING')
                """, Integer.class, id, me.userId());
        if (dup != null && dup > 0) {
            throw ApiException.conflict("DUPLICATE_APPLICATION", "You already have an active application on this contract.");
        }
        Instant now = clock.instant();
        UUID appId = UUID.randomUUID();
        boolean hasCounter = req != null && (req.counterSharePaise() != null || (req.counterScheduleNote() != null && !req.counterScheduleNote().isBlank()));
        jdbc.update("""
                INSERT INTO contract_applications (id, contract_id, applicant_user_id, applicant_team_id, counter_share_paise, counter_schedule_note, message, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, appId, id, me.userId(), applicantTeamId, req != null ? req.counterSharePaise() : null,
                req != null ? blankToNull(req.counterScheduleNote()) : null,
                req != null ? blankToNull(req.message()) : null,
                hasCounter ? "NEGOTIATING" : "PENDING",
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        if ("OPEN".equals(c.status) && hasCounter) {
            jdbc.update("UPDATE open_contracts SET status='NEGOTIATING', updated_at=? WHERE id=?", java.sql.Timestamp.from(now), id);
        }
        notifications.createAndDispatch(c.orgUserId, "CONTRACT", "INFO",
                hasCounter ? "New counteroffer on contract" : "New contract application",
                "Review the proposal in Play → Open Contracts.", "/contracts?id=" + id,
                null, "CONTRACT", id, false, now, null);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("applicationId", appId, "status", hasCounter ? "NEGOTIATING" : "PENDING"));
    }

    @PostMapping("/{id}/applications/{appId}/select")
    @Transactional
    public Map<String, Object> selectOpponent(@PathVariable UUID id, @PathVariable UUID appId) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        requireOrganizer(c, me.userId());
        if (!Set.of("OPEN", "NEGOTIATING").contains(c.status)) {
            throw ApiException.conflict("INVALID_STATE", "An opponent has already been selected or contract is closed.");
        }
        var apps = jdbc.query("""
                SELECT applicant_user_id, applicant_team_id, status FROM contract_applications WHERE id=? AND contract_id=? FOR UPDATE
                """, (r, i) -> new Object[]{SqlUuid.get(r, "applicant_user_id"), SqlUuid.get(r, "applicant_team_id"), r.getString("status")}, appId, id);
        if (apps.isEmpty()) throw ApiException.notFound("APPLICATION_NOT_FOUND", "Application not found.");
        if (!Set.of("PENDING", "NEGOTIATING").contains(apps.get(0)[2])) {
            throw ApiException.conflict("APPLICATION_CLOSED", "Application is no longer active.");
        }
        UUID oppUserId = (UUID) apps.get(0)[0];
        UUID oppTeamId = (UUID) apps.get(0)[1];
        if (oppTeamId != null) {
            teamService.requireOfficialRepresentative(teamService.requireTeam(oppTeamId), oppUserId);
            requireSeparateTeams(c.orgTeamId, oppTeamId);
        }
        Instant now = clock.instant();
        jdbc.update("UPDATE contract_applications SET status='SELECTED', updated_at=? WHERE id=?", java.sql.Timestamp.from(now), appId);
        jdbc.update("UPDATE contract_applications SET status='SUPERSEDED', updated_at=? WHERE contract_id=? AND id<>? AND status IN ('PENDING','NEGOTIATING')",
                java.sql.Timestamp.from(now), id, appId);
        jdbc.update("UPDATE open_contracts SET opponent_user_id=?, opponent_team_id=?, status='AWAITING_ACCEPTANCE', updated_at=? WHERE id=?",
                oppUserId, oppTeamId, java.sql.Timestamp.from(now), id);
        notifications.createAndDispatch(oppUserId, "CONTRACT", "INFO", "Selected for contract agreement",
                "Review and accept the current terms version to lock this contract.", "/contracts?id=" + id,
                null, "CONTRACT", id, false, now, null);
        return detail(id);
    }

    @PostMapping("/{id}/applications/{appId}/reject")
    @Transactional
    public Map<String, Object> rejectApplication(@PathVariable UUID id, @PathVariable UUID appId) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        requireOrganizer(c, me.userId());
        jdbc.update("UPDATE contract_applications SET status='REJECTED', updated_at=? WHERE id=? AND contract_id=? AND status IN ('PENDING','NEGOTIATING')",
                java.sql.Timestamp.from(clock.instant()), appId, id);
        return detail(id);
    }

    /** Material revision creates a new immutable version and invalidates prior acceptances. */
    @PostMapping("/{id}/revise")
    @Transactional
    public Map<String, Object> revise(@PathVariable UUID id, @Valid @RequestBody ReviseContractRequest req) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        String side = requireParty(c, me.userId());
        if (Set.of("CANCELLED", "EXPIRED", "COMPLETED").contains(c.status)) {
            throw ApiException.conflict("CONTRACT_CLOSED", "Closed contracts cannot be revised.");
        }
        if (Set.of("CONFIRMED","ACTIVE","DISPUTED").contains(c.status))
            throw ApiException.conflict("TERMS_LOCKED","An active or disputed match cannot be rewritten.");
        int nextVer = c.currentVersion + 1;
        Instant now = clock.instant();
        long newTotal = req.estimatedTotalPaise() != null ? Math.max(0L, req.estimatedTotalPaise()) : c.totalPaise;
        String newSplit = req.splitMode() != null && SPLIT_MODES.contains(req.splitMode().toUpperCase())
                ? req.splitMode().toUpperCase() : c.splitMode;
        long[] shares = computeShares(newTotal, newSplit, req.organizerSharePaise(), req.opponentSharePaise());
        int newMatchCount = req.matchCount() != null ? Math.max(1, Math.min(12, req.matchCount())) : c.matchCount;
        int newPlayers = req.playersPerSide() != null ? Math.max(1, Math.min(30, req.playersPerSide())) : c.playersPerSide;
        if (newMatchCount!=c.matchCount || newPlayers<(c.orgTeamId==null ? 1 : 2)
                || c.orgTeamId==null && newPlayers!=c.playersPerSide)
            throw ApiException.badRequest("SCHEDULE_CHANGE","Keep the existing fixture count and a valid side size.");
        if (c.venueConfirmed && c.matchCount==1 && newTotal!=c.totalPaise)
            throw ApiException.conflict("BOOKED_PRICE","The booking sets the total cost.");
        var costs=MoneyUtils.splitEqualPaise(newTotal,newMatchCount);
        for(int i=0;i<costs.size();i++) jdbc.update("UPDATE contract_fixtures SET cost_paise=? WHERE contract_id=? AND sequence_no=?",costs.get(i),id,i+1);
        String newTime = req.preferredTimeLabel() != null ? blankToNull(req.preferredTimeLabel()) : c.preferredTimeLabel;
        String newRules = req.rulesText() != null ? blankToNull(req.rulesText()) : c.rulesText;

        jdbc.update("""
                UPDATE open_contracts SET current_version=?, estimated_total_paise=?, split_mode=?,
                    organizer_share_paise=?, opponent_share_paise=?, match_count=?, players_per_side=?,
                    preferred_time_label=?, rules_text=?,
                    status=IF(opponent_user_id IS NULL, 'OPEN', 'AWAITING_ACCEPTANCE'),
                    updated_at=?
                WHERE id=?
                """, nextVer, newTotal, newSplit, shares[0], shares[1], newMatchCount, newPlayers, newTime, newRules,
                java.sql.Timestamp.from(now), id);

        String snap = JsonUtils.toJson(Map.ofEntries(
                Map.entry("version", nextVer),
                Map.entry("revisedBySide", side),
                Map.entry("estimatedTotalPaise", newTotal),
                Map.entry("splitMode", newSplit),
                Map.entry("organizerSharePaise", shares[0]),
                Map.entry("opponentSharePaise", shares[1]),
                Map.entry("matchCount", newMatchCount),
                Map.entry("playersPerSide", newPlayers),
                Map.entry("preferredTimeLabel", Objects.toString(newTime, "")),
                Map.entry("rulesText", Objects.toString(newRules, ""))));
        jdbc.update("""
                INSERT INTO contract_versions (id, contract_id, version_number, terms_json, change_note, proposed_by_user_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), id, nextVer, snap, req.changeNote().trim(), me.userId(), java.sql.Timestamp.from(now));
        audit.record(me.userId(), "CONTRACT_REVISED", "CONTRACT", id, null, c.orgTeamId, Map.of("version", nextVer));
        return detail(id);
    }

    /** Explicit dual acceptance of the exact current version. */
    @PostMapping("/{id}/accept")
    @Transactional
    public Map<String, Object> accept(@PathVariable UUID id, @Valid @RequestBody AcceptContractRequest req) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        String side = requireParty(c, me.userId());
        if (c.oppUserId == null) {
            throw ApiException.conflict("OPPONENT_REQUIRED", "Select an opponent before locking mutual acceptance.");
        }
        if (req.expectedVersion() != c.currentVersion) {
            throw ApiException.conflict("STALE_VERSION", "Terms changed to version " + c.currentVersion + ". Review and accept the latest version.");
        }
        if (Set.of("CANCELLED", "EXPIRED", "COMPLETED").contains(c.status)) {
            throw ApiException.conflict("CONTRACT_CLOSED", "Closed contracts cannot be accepted.");
        }
        if (c.expiresAt != null && !c.expiresAt.isAfter(clock.instant())) {
            throw ApiException.conflict("CONTRACT_EXPIRED", "This contract has expired and cannot be accepted.");
        }
        Instant now = clock.instant();
        if (!"AWAITING_ACCEPTANCE".equals(c.status))
            throw ApiException.conflict("ACCEPTANCE_CLOSED","This version is no longer awaiting acceptance.");
        if (!jdbc.queryForList("SELECT id FROM contract_acceptances WHERE contract_id=? AND version_number=? AND (side=? OR actor_user_id=?)",
                id,c.currentVersion,side,me.userId()).isEmpty())
            throw ApiException.conflict("ALREADY_ACCEPTED","Each side must accept once through independent representatives.");
        UUID teamId = "ORGANIZER".equals(side) ? c.orgTeamId : c.oppTeamId;
        jdbc.update("""
                INSERT INTO contract_acceptances (id, contract_id, version_number, side, actor_user_id, team_id, accepted_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), id, c.currentVersion, side, me.userId(), teamId, java.sql.Timestamp.from(now));
        Integer both = jdbc.queryForObject("""
                SELECT COUNT(DISTINCT side) FROM contract_acceptances WHERE contract_id=? AND version_number=?
                """, Integer.class, id, c.currentVersion);
        if (both != null && both >= 2) {
            if (c.oppTeamId != null) requireSeparateTeams(c.orgTeamId, c.oppTeamId);
            String next = (c.venueConfirmed || "OPPONENT_FIRST".equals(c.contractType) && c.venueId == null)
                    ? ("OPPONENT_FIRST".equals(c.contractType) && !c.venueConfirmed ? "AWAITING_VENUE_CONFIRMATION" : "CONFIRMED")
                    : "AWAITING_VENUE_CONFIRMATION";
            if ("CONFIRMED".equals(next) && c.orgTeamId!=null) schedule.linkFirst(id,c.orgTeamId,c.oppTeamId);
            jdbc.update("UPDATE open_contracts SET status=?, updated_at=? WHERE id=?", next, java.sql.Timestamp.from(now), id);
            notifications.createAndDispatch(c.orgUserId, "CONTRACT", "INFO", "Contract mutually accepted",
                    "Both sides accepted version " + c.currentVersion + ".", "/contracts?id=" + id, null, "CONTRACT", id, false, now, null);
            notifications.createAndDispatch(c.oppUserId, "CONTRACT", "INFO", "Contract mutually accepted",
                    "Both sides accepted version " + c.currentVersion + ".", "/contracts?id=" + id, null, "CONTRACT", id, false, now, null);
        } else {
            jdbc.update("UPDATE open_contracts SET status='AWAITING_ACCEPTANCE', updated_at=? WHERE id=?", java.sql.Timestamp.from(now), id);
        }
        return detail(id);
    }

    @PostMapping("/{id}/confirm-venue")
    @Transactional
    public Map<String, Object> confirmVenue(@PathVariable UUID id, @Valid @RequestBody ConfirmVenueRequest req) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        String side=requireParty(c,me.userId());
        if (!Set.of("OPEN","NEGOTIATING","AWAITING_ACCEPTANCE","AWAITING_VENUE_CONFIRMATION").contains(c.status))
            throw ApiException.conflict("TERMS_LOCKED","This contract cannot change venue.");
        if (req.bookingId().equals(c.booking)) return detail(id);
        var b = bookingService.requireBooking(req.bookingId());
        UUID party="ORGANIZER".equals(side)?c.orgTeamId:c.oppTeamId;
        if (!b.getBookedByUserId().equals(me.userId()) || (b.getTeamId()!=null && !b.getTeamId().equals(party)))
            throw ApiException.forbidden("BOOKING_NOT_OWNED","Attach a booking you made for your side.");
        schedule.validateBooking(b.getId(),c.format,2*(c.playersPerSide+c.subs));
        int version=c.currentVersion+1;
        long total=c.matchCount==1?b.getQuotedTotalPaise():c.totalPaise;
        long[] shares = "CUSTOM".equals(c.splitMode) ? jdbc.queryForObject(
                "SELECT organizer_share_paise,opponent_share_paise FROM open_contracts WHERE id=?",
                (r,i)->computeShares(total,"CUSTOM",r.getLong(1),r.getLong(2)),id)
                : computeShares(total,c.splitMode,null,null);
        jdbc.update("""
                UPDATE open_contracts SET venue_id=?,booking_id=?,venue_confirmed=TRUE,current_version=?,
                    duration_min=?,estimated_total_paise=?,organizer_share_paise=?,opponent_share_paise=?,
                    status=IF(opponent_user_id IS NULL,'OPEN','AWAITING_ACCEPTANCE'),updated_at=UTC_TIMESTAMP(6)
                WHERE id=?
                """,b.getVenueId(),b.getId(),version,java.time.Duration.between(b.getStartAt(),b.getEndAt()).toMinutes(),
                total,shares[0],shares[1],id);
        assignSlot(id,b.getId());
        String snapshot=JsonUtils.toJson(Map.of("bookingId",b.getId(),"venueId",b.getVenueId(),
                "start",b.getStartAt().toString(),"end",b.getEndAt().toString(),"totalPaise",total,
                "organizerSharePaise",shares[0],"opponentSharePaise",shares[1],"previousVersion",c.currentVersion));
        jdbc.update("""
                INSERT INTO contract_versions (id,contract_id,version_number,terms_json,change_note,proposed_by_user_id,created_at)
                VALUES(?,?,?,?,?,?,UTC_TIMESTAMP(6))
                """,UUID.randomUUID(),id,version,snapshot,"Booking and slot updated",me.userId());
        audit.record(me.userId(),"CONTRACT_VENUE","CONTRACT",id,b.getVenueId(),party,Map.of("version",version));
        return detail(id);
    }

    private void assignSlot(UUID id,UUID booking) {
        if (jdbc.update("""
                UPDATE contract_fixtures cf JOIN bookings b ON b.id=?
                SET cf.venue_id=b.venue_id,cf.scheduled_start_at=b.start_at,cf.scheduled_end_at=b.end_at,
                    cf.status='SCHEDULED',cf.notes='Confirmed booking',cf.cost_paise=b.quoted_total_paise
                WHERE cf.contract_id=? AND cf.sequence_no=1 AND cf.status IN ('PENDING','SCHEDULED')
                """,booking,id)!=1)
            throw ApiException.conflict("FIXTURE_CLOSED","First fixture is already closed.");
    }

    /** Independent fixture update: cancelling one fixture never cancels the entire multi-match contract. */
    @PostMapping("/{id}/fixtures/{cfId}/status")
    @Transactional
    public Map<String, Object> updateFixtureStatus(@PathVariable UUID id, @PathVariable UUID cfId,
                                                   @Valid @RequestBody FixtureStatusRequest req) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        requireParty(c, me.userId());
        String next = req.status().trim().toUpperCase();
        if ("COMPLETED".equals(next) || Set.of("COMPLETED","CANCELLED","DISPUTED").contains(c.status)
                || !jdbc.queryForList("SELECT id FROM contract_fixtures WHERE id=? AND fixture_id IS NOT NULL",cfId).isEmpty())
            throw ApiException.conflict("MATCH_CENTRE_REQUIRED","Use Match Centre for linked games. Only verified results complete matches.");
        if (!ALLOWED_FIXTURE_STATUSES.contains(next)) {
            throw ApiException.badRequest("INVALID_FIXTURE_STATUS", "Choose SCHEDULED, COMPLETED, CANCELLED, or DISPUTED.");
        }
        var currentRows = jdbc.queryForList("SELECT status FROM contract_fixtures WHERE id=? AND contract_id=? FOR UPDATE",
                String.class, cfId, id);
        if (currentRows.isEmpty()) {
            throw ApiException.notFound("CONTRACT_FIXTURE_NOT_FOUND", "Contract fixture not found.");
        }
        String currentStatus = currentRows.get(0);
        if (Set.of("COMPLETED", "CANCELLED").contains(currentStatus)) {
            throw ApiException.conflict("FIXTURE_TERMINAL", "A " + currentStatus.toLowerCase() + " fixture cannot be modified.");
        }
        jdbc.update("UPDATE contract_fixtures SET status=?, notes=COALESCE(?, notes) WHERE id=? AND contract_id=?",
                next, blankToNull(req.notes()), cfId, id);
        if ("COMPLETED".equals(next) || "CANCELLED".equals(next)) {
            Integer remaining = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM contract_fixtures WHERE contract_id=? AND status NOT IN ('COMPLETED','CANCELLED')
                    """, Integer.class, id);
            Integer completedCount = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM contract_fixtures WHERE contract_id=? AND status='COMPLETED'
                    """, Integer.class, id);
            if (remaining != null && remaining == 0) {
                String terminal = (completedCount != null && completedCount > 0) ? "COMPLETED" : "CANCELLED";
                jdbc.update("UPDATE open_contracts SET status=?, updated_at=? WHERE id=?", terminal, java.sql.Timestamp.from(clock.instant()), id);
            } else if ("COMPLETED".equals(next)) {
                jdbc.update("UPDATE open_contracts SET status='ACTIVE', updated_at=? WHERE id=? AND status='CONFIRMED'", java.sql.Timestamp.from(clock.instant()), id);
            }
        }
        return detail(id);
    }

    /** Evidence-backed no-show report; only allowed when mutually agreed prior to match. */
    @PostMapping("/{id}/fixtures/{cfId}/no-show")
    @Transactional
    public ResponseEntity<Map<String, Object>> reportNoShow(@PathVariable UUID id, @PathVariable UUID cfId,
                                                            @Valid @RequestBody NoShowRequest req) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        String side = requireParty(c, me.userId());
        if (!c.noShowPolicyEnabled) {
            throw ApiException.conflict("POLICY_NOT_AGREED", "No-show reporting requires a mutually accepted no-show policy in this contract.");
        }
        if (!Set.of("CONFIRMED", "ACTIVE", "DISPUTED").contains(c.status)) {
            throw ApiException.conflict("NOT_MUTUALLY_CONFIRMED", "Contract must be mutually confirmed before reporting absences.");
        }
        var fxStatuses = jdbc.queryForList("SELECT status FROM contract_fixtures WHERE id=? AND contract_id=? FOR UPDATE",
                String.class, cfId, id);
        if (fxStatuses.isEmpty()) {
            throw ApiException.notFound("CONTRACT_FIXTURE_NOT_FOUND", "Contract fixture not found.");
        }
        if (Set.of("COMPLETED", "CANCELLED", "NO_SHOW_REPORTED").contains(fxStatuses.get(0))) {
            throw ApiException.conflict("FIXTURE_TERMINAL", "No-show cannot be reported on a fixture in status " + fxStatuses.get(0) + ".");
        }
        UUID offendingTeam = "ORGANIZER".equals(side) ? c.oppTeamId : c.orgTeamId;
        UUID offendingUser = "ORGANIZER".equals(side) ? c.oppUserId : c.orgUserId;
        Instant now = clock.instant();
        UUID nsId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO contract_no_show_records (id, contract_id, contract_fixture_id, offending_team_id, offending_user_id, reported_by_user_id, evidence_note, status, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'REPORTED', ?)
                """, nsId, id, cfId, offendingTeam, offendingUser, me.userId(), req.evidenceNote().trim(), java.sql.Timestamp.from(now));
        jdbc.update("UPDATE contract_fixtures SET status='NO_SHOW_REPORTED' WHERE id=? AND contract_id=?", cfId, id);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", nsId, "status", "REPORTED"));
    }

    @PostMapping("/{id}/no-show/{nsId}/resolve")
    @Transactional
    public Map<String, Object> resolveNoShow(@PathVariable UUID id, @PathVariable UUID nsId,
                                             @Valid @RequestBody ResolveNoShowRequest req) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        String status = req.status().trim().toUpperCase();
        var nsRows = jdbc.queryForList("SELECT status FROM contract_no_show_records WHERE id=? AND contract_id=? FOR UPDATE",
                String.class, nsId, id);
        if (nsRows.isEmpty()) {
            throw ApiException.notFound("NO_SHOW_NOT_FOUND", "No-show record not found.");
        }
        if ("DISPUTED".equals(status)) {
            requireParty(c, me.userId());
            if (Set.of("CONFIRMED", "REVERSED").contains(nsRows.get(0))) {
                throw ApiException.conflict("NO_SHOW_DECIDED", "A moderator-decided no-show record cannot be reopened by participants.");
            }
            jdbc.update("UPDATE contract_no_show_records SET status='DISPUTED', resolution_note=? WHERE id=? AND contract_id=?",
                    req.note(), nsId, id);
            jdbc.update("UPDATE open_contracts SET status='DISPUTED', updated_at=? WHERE id=?", java.sql.Timestamp.from(clock.instant()), id);
        } else if (Set.of("CONFIRMED", "REVERSED").contains(status)) {
            if (!me.isModeratorOrAdmin()) {
                throw ApiException.forbidden("MODERATOR_REQUIRED", "Only a moderator can confirm or reverse a no-show record.");
            }
            jdbc.update("UPDATE contract_no_show_records SET status=?, moderator_user_id=?, resolution_note=?, decided_at=? WHERE id=? AND contract_id=?",
                    status, me.userId(), req.note(), java.sql.Timestamp.from(clock.instant()), nsId, id);
        } else {
            throw ApiException.badRequest("INVALID_STATUS", "Choose DISPUTED, CONFIRMED, or REVERSED.");
        }
        return detail(id);
    }

    @PostMapping("/{id}/cancel")
    @Transactional
    public Map<String, Object> cancel(@PathVariable UUID id) {
        var me = CurrentUser.require();
        var c = lockContract(id);
        requireParty(c, me.userId());
        if (Set.of("COMPLETED", "CANCELLED").contains(c.status)) {
            throw ApiException.conflict("ALREADY_CLOSED", "Contract is already closed.");
        }
        if (Set.of("DISPUTED","ACTIVE","CONFIRMED").contains(c.status)
                && !jdbc.queryForList("SELECT id FROM contract_fixtures WHERE contract_id=? AND fixture_id IS NOT NULL AND status NOT IN ('CANCELLED','COMPLETED')",id).isEmpty())
            throw ApiException.conflict("MATCH_CENTRE_REQUIRED","Review the linked match in Match Centre.");
        Instant now = clock.instant();
        jdbc.update("UPDATE open_contracts SET status='CANCELLED', updated_at=? WHERE id=?", java.sql.Timestamp.from(now), id);
        jdbc.update("UPDATE contract_applications SET status='SUPERSEDED', updated_at=? WHERE contract_id=? AND status IN ('PENDING','NEGOTIATING')",
                java.sql.Timestamp.from(now), id);
        return detail(id);
    }

    private LockedContract lockContract(UUID id) {
        var rows = jdbc.query("""
                SELECT id, organizer_user_id, organizer_team_id, opponent_user_id, opponent_team_id,
                       contract_type, status, current_version, match_count, players_per_side,
                       estimated_total_paise, split_mode, preferred_time_label, rules_text,
                       venue_id, venue_confirmed, no_show_policy_enabled, expires_at,sport_format_id,booking_id,substitutes_per_side
                FROM open_contracts WHERE id=? FOR UPDATE
                """, (r, i) -> new LockedContract(
                    SqlUuid.get(r, "id"), SqlUuid.get(r, "organizer_user_id"), SqlUuid.get(r, "organizer_team_id"),
                    SqlUuid.get(r, "opponent_user_id"), SqlUuid.get(r, "opponent_team_id"),
                    r.getString("contract_type"), r.getString("status"), r.getInt("current_version"),
                    r.getInt("match_count"), r.getInt("players_per_side"), r.getLong("estimated_total_paise"),
                    r.getString("split_mode"), r.getString("preferred_time_label"), r.getString("rules_text"),
                    SqlUuid.get(r, "venue_id"), r.getBoolean("venue_confirmed"), r.getBoolean("no_show_policy_enabled"),
                    r.getTimestamp("expires_at") == null ? null : r.getTimestamp("expires_at").toInstant(),
                    SqlUuid.get(r,"sport_format_id"),SqlUuid.get(r,"booking_id"),r.getInt("substitutes_per_side")), id);
        if (rows.isEmpty()) throw ApiException.notFound("CONTRACT_NOT_FOUND", "Contract not found.");
        var locked=rows.get(0);
        if (Set.of("DRAFT","OPEN","NEGOTIATING","AWAITING_ACCEPTANCE","AWAITING_VENUE_CONFIRMATION","EXPIRED").contains(locked.status)
                && locked.expiresAt!=null && !locked.expiresAt.isAfter(clock.instant()))
            throw ApiException.conflict("CONTRACT_EXPIRED","The offer deadline has passed.");
        return locked;
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=60000)
    @Transactional
    public void expireOffers() {
        jdbc.update("""
                UPDATE open_contracts SET status='EXPIRED',updated_at=UTC_TIMESTAMP(6)
                WHERE status IN ('DRAFT','OPEN','NEGOTIATING','AWAITING_ACCEPTANCE','AWAITING_VENUE_CONFIRMATION')
                AND expires_at<=? LIMIT 200
                """,java.sql.Timestamp.from(clock.instant()));
    }

    private void requireSeparateTeams(UUID host, UUID opponent) {
        if (!jdbc.queryForList("""
                SELECT 1 FROM team_memberships a JOIN team_memberships b ON a.user_id=b.user_id
                WHERE a.team_id=? AND b.team_id=? AND a.status='ACTIVE' AND b.status='ACTIVE' LIMIT 1
                """, host, opponent).isEmpty())
            throw ApiException.conflict("SHARED_PLAYER", "Teams share an active member and cannot contract against each other.");
    }

    private boolean represents(UUID actor, UUID original, UUID team) {
        return team==null ? actor.equals(original) : teamService.isOfficialRepresentative(team,actor);
    }

    private void requireOrganizer(LockedContract c, UUID userId) {
        boolean ok = represents(userId,c.orgUserId,c.orgTeamId);
        if (!ok) throw ApiException.forbidden("ORGANIZER_REQUIRED", "Only the contract organizer can perform this action.");
    }

    private String requireParty(LockedContract c, UUID userId) {
        if (represents(userId,c.orgUserId,c.orgTeamId)) return "ORGANIZER";
        if (represents(userId,c.oppUserId,c.oppTeamId)) return "OPPONENT";
        throw ApiException.forbidden("CONTRACT_ACCESS_DENIED", "Only authorized contract participants can perform this action.");
    }

    private long[] computeShares(long total, String splitMode, Long orgCustom, Long oppCustom) {
        return switch (splitMode) {
            case "ORGANIZER_PAYS" -> new long[]{total, 0L};
            case "OPPONENT_PAYS" -> new long[]{0L, total};
            case "CUSTOM" -> {
                long o = orgCustom == null ? total / 2 : Math.max(0L, orgCustom);
                long p = oppCustom == null ? Math.max(0L, total - o) : Math.max(0L, oppCustom);
                if (o>total || p!=total-o || orgCustom!=null && orgCustom<0 || oppCustom!=null && oppCustom<0)
                    throw ApiException.badRequest("INVALID_SPLIT","Contributions must add up to the agreed total.");
                yield new long[]{o, p};
            }
            default -> {
                long half = total / 2;
                yield new long[]{total - half, half};
            }
        };
    }

    private Map<String, Object> summaryRow(java.sql.ResultSet r) throws java.sql.SQLException {
        String status = r.getString("status");
        boolean venueConfirmed = r.getBoolean("venue_confirmed");
        String actionLabel = switch (status) {
            case "OPEN" -> venueConfirmed ? "Venue already booked" : "Open for opponents";
            case "NEGOTIATING" -> "Negotiation ongoing";
            case "AWAITING_ACCEPTANCE" -> "Awaiting acceptance";
            case "AWAITING_VENUE_CONFIRMATION" -> "Action required";
            case "CONFIRMED", "ACTIVE" -> "Confirmed";
            default -> status;
        };
        var map = new LinkedHashMap<String, Object>();
        map.put("id", SqlUuid.get(r, "id"));
        map.put("contractRef", r.getString("contract_ref"));
        map.put("organizerUserId", SqlUuid.get(r, "organizer_user_id"));
        map.put("organizerName", r.getString("org_user_name"));
        map.put("organizerTeamId", Objects.toString(r.getString("organizer_team_id"), ""));
        map.put("organizerTeamName", Objects.toString(r.getString("org_team_name"), ""));
        map.put("opponentUserId", Objects.toString(r.getString("opponent_user_id"), ""));
        map.put("opponentName", Objects.toString(r.getString("opp_user_name"), ""));
        map.put("opponentTeamId", Objects.toString(r.getString("opponent_team_id"), ""));
        map.put("opponentTeamName", Objects.toString(r.getString("opp_team_name"), ""));
        map.put("sportCode", r.getString("sport_code"));
        map.put("sportFormatId", SqlUuid.get(r, "sport_format_id"));
        map.put("contractType", r.getString("contract_type"));
        map.put("intent", r.getString("intent"));
        map.put("title", r.getString("title"));
        map.put("summary", Objects.toString(r.getString("summary"), ""));
        map.put("matchCount", r.getInt("match_count"));
        map.put("playersPerSide", r.getInt("players_per_side"));
        map.put("substitutesPerSide", r.getInt("substitutes_per_side"));
        map.put("durationMin", r.getInt("duration_min"));
        map.put("scoringFormat", Objects.toString(r.getString("scoring_format"), ""));
        map.put("rulesText", Objects.toString(r.getString("rules_text"), ""));
        map.put("equipmentNotes", Objects.toString(r.getString("equipment_notes"), ""));
        map.put("districtName", Objects.toString(r.getString("district_name"), ""));
        map.put("areaLabel", Objects.toString(r.getString("area_label"), ""));
        map.put("venueName", Objects.toString(r.getString("venue_name"), ""));
        map.put("venueConfirmed", venueConfirmed);
        map.put("scheduleMode", r.getString("schedule_mode"));
        map.put("startDate", r.getDate("start_date") == null ? "" : r.getDate("start_date").toString());
        map.put("endDate", r.getDate("end_date") == null ? "" : r.getDate("end_date").toString());
        map.put("preferredTimeLabel", Objects.toString(r.getString("preferred_time_label"), ""));
        map.put("recurrenceRule", Objects.toString(r.getString("recurrence_rule"), ""));
        map.put("estimatedTotalPaise", r.getLong("estimated_total_paise"));
        map.put("splitMode", r.getString("split_mode"));
        map.put("organizerSharePaise", r.getLong("organizer_share_paise"));
        map.put("opponentSharePaise", r.getLong("opponent_share_paise"));
        map.put("paymentDeadlineNote", Objects.toString(r.getString("payment_deadline_note"), ""));
        map.put("cancellationPolicy", Objects.toString(r.getString("cancellation_policy"), ""));
        map.put("reschedulingPolicy", Objects.toString(r.getString("rescheduling_policy"), ""));
        map.put("replacementPolicy", Objects.toString(r.getString("replacement_policy"), ""));
        map.put("noShowPolicyEnabled", r.getBoolean("no_show_policy_enabled"));
        map.put("noShowStrikeThreshold", r.getInt("no_show_strike_threshold"));
        map.put("noShowPenaltyNote", Objects.toString(r.getString("no_show_penalty_note"), ""));
        map.put("skillPreference", r.getString("skill_preference"));
        map.put("status", status);
        map.put("actionLabel", actionLabel);
        map.put("currentVersion", r.getInt("current_version"));
        map.put("applicationCount", r.getInt("app_count"));
        map.put("expiresAt", r.getTimestamp("expires_at") == null ? "" : r.getTimestamp("expires_at").toInstant().toString());
        return map;
    }

    private UUID nullableUuid(Object v) {
        if (v == null || "".equals(v)) return null;
        return v instanceof UUID u ? u : UUID.fromString(v.toString());
    }

    private String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private Instant parseInstant(String raw, String field) {
        try { return Instant.parse(raw.trim()); }
        catch (Exception ex) { throw ApiException.badRequest("INVALID_DATE", field + " must be a valid ISO-8601 UTC timestamp."); }
    }

    private LocalDate parseDate(String raw, String field) {
        try { return LocalDate.parse(raw.trim()); }
        catch (Exception ex) { throw ApiException.badRequest("INVALID_DATE", field + " must be formatted YYYY-MM-DD."); }
    }

    private record LockedContract(UUID id, UUID orgUserId, UUID orgTeamId, UUID oppUserId, UUID oppTeamId,
                                  String contractType, String status, int currentVersion, int matchCount,
                                  int playersPerSide, long totalPaise, String splitMode,
                                  String preferredTimeLabel, String rulesText, UUID venueId,
                                  boolean venueConfirmed, boolean noShowPolicyEnabled, Instant expiresAt,UUID format,UUID booking,int subs) {}

    public record CreateContractRequest(
            @NotNull UUID sportFormatId, UUID organizerTeamId, @NotBlank String contractType, String intent,
            @NotBlank String title, String summary, Integer matchCount, Integer playersPerSide,
            Integer substitutesPerSide, Integer durationMin, String scoringFormat, @jakarta.validation.constraints.Size(max=1000) String rulesText,
            String equipmentNotes, UUID districtId, String areaLabel, UUID venueId, UUID bookingId,
            String scheduleMode, String startDate, String endDate, String preferredTimeLabel,
            String recurrenceRule, long estimatedTotalPaise, String splitMode, Long organizerSharePaise,
            Long opponentSharePaise, String paymentDeadlineNote, String cancellationPolicy,
            String reschedulingPolicy, String replacementPolicy, Boolean noShowPolicyEnabled,
            Integer noShowStrikeThreshold, String noShowPenaltyNote, String skillPreference,
            String expiresAt, Boolean saveAsDraft) {}

    public record ApplyContractRequest(UUID applicantTeamId, Long counterSharePaise, String counterScheduleNote, String message) {}
    public record ReviseContractRequest(@NotBlank String changeNote, Long estimatedTotalPaise, String splitMode,
                                        Long organizerSharePaise, Long opponentSharePaise, Integer matchCount,
                                        Integer playersPerSide, String preferredTimeLabel, String rulesText) {}
    public record AcceptContractRequest(int expectedVersion) {}
    public record ConfirmVenueRequest(@NotNull UUID bookingId) {}
    public record FixtureStatusRequest(@NotBlank String status, String notes) {}
    public record NoShowRequest(@NotBlank String evidenceNote) {}
    public record ResolveNoShowRequest(@NotBlank String status, String note) {}
}
