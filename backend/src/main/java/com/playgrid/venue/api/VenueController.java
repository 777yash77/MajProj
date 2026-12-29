package com.playgrid.venue.api;

import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.GeoUtils;
import com.playgrid.venue.application.VenueAccessService;
import com.playgrid.venue.domain.Resource;
import com.playgrid.venue.domain.ResourceBlock;
import com.playgrid.venue.domain.Venue;
import com.playgrid.venue.domain.VenueStaff;
import com.playgrid.venue.persistence.ResourceBlockRepository;
import com.playgrid.venue.persistence.ResourceRepository;
import com.playgrid.venue.persistence.VenueRepository;
import com.playgrid.venue.persistence.VenueStaffRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
public class VenueController {
    private final VenueRepository venueRepo;
    private final ResourceRepository resourceRepo;
    private final ResourceBlockRepository blockRepo;
    private final VenueStaffRepository staffRepo;
    private final VenueAccessService access;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Clock clock;

    public VenueController(VenueRepository venueRepo, ResourceRepository resourceRepo,
                           ResourceBlockRepository blockRepo, VenueStaffRepository staffRepo,
                           VenueAccessService access, JdbcTemplate jdbc, AuditService audit, Clock clock) {
        this.venueRepo = venueRepo;
        this.resourceRepo = resourceRepo;
        this.blockRepo = blockRepo;
        this.staffRepo = staffRepo;
        this.access = access;
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
    }

    /** Public discovery of APPROVED venues only (no camera URLs, no internal staff details). */
    @GetMapping("/venues")
    public List<PublicVenueDto> discover(
            @RequestParam(required = false) UUID districtId,
            @RequestParam(required = false) UUID sportFormatId,
            @RequestParam(required = false) Long maxPricePaise,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon,
            @RequestParam(required = false) Double radiusKm
    ) {
        // Filter and order before fetching the resource inventory. A fixed three queries per page.
        var venueIds = jdbc.queryForList("""
                SELECT v.id FROM venues v WHERE v.approval_status='APPROVED' AND (? IS NULL OR v.district_id=?)
                AND ((? IS NULL AND ? IS NULL) OR EXISTS(
                  SELECT 1 FROM resources r WHERE r.venue_id=v.id AND r.active AND (? IS NULL OR r.base_price_per_hour_paise<=?)
                  AND (? IS NULL OR EXISTS (SELECT 1 FROM resource_sport_formats rf WHERE rf.resource_id=r.id AND rf.sport_format_id=?))))
                ORDER BY ABS(v.latitude-?)+ABS(v.longitude-?),v.id LIMIT 100
                """,UUID.class,districtId,districtId,sportFormatId,maxPricePaise,maxPricePaise,maxPricePaise,sportFormatId,sportFormatId,lat,lon);
        if (venueIds.isEmpty()) return List.of();
        var inventory = new java.util.HashMap<UUID, List<ResourceDto>>();
        String slots = String.join(",", java.util.Collections.nCopies(venueIds.size(), "?"));
        var resources = jdbc.query("""
                SELECT r.*,GROUP_CONCAT(rf.sport_format_id ORDER BY rf.sport_format_id) formats
                FROM resources r LEFT JOIN resource_sport_formats rf ON rf.resource_id=r.id
                WHERE r.active AND r.venue_id IN (
                """ + slots + ") GROUP BY r.id ORDER BY r.name", (r,i) -> new ResourceDto(
                SqlUuid.get(r,"id"),SqlUuid.get(r,"venue_id"),r.getString("name"),r.getString("surface_type"),
                r.getString("timezone"),r.getInt("capacity_players"),r.getLong("base_price_per_hour_paise"),
                r.getInt("slot_duration_min"),r.getInt("cancellation_cutoff_hours"),r.getString("cancellation_policy_text"),
                r.getString("formats")==null ? List.of() : java.util.Arrays.stream(r.getString("formats").split(",")).map(SqlUuid::from).toList()),
                venueIds.toArray());
        resources.forEach(r -> inventory.computeIfAbsent(r.venueId(),key -> new java.util.ArrayList<>()).add(r));
        return venueRepo.findAllById(venueIds).stream()
                .map(v -> {
                    Double dist = (lat != null && lon != null) ? GeoUtils.haversineKm(lat, lon, v.getLatitude(), v.getLongitude()) : null;
                    var res = inventory.getOrDefault(v.getId(),List.of());
                    return new PublicVenueDto(v.getId(), v.getName(), v.getDistrictId(), v.getAreaLabel(),
                            v.getAddressPublic(), v.getContactPreference(), v.getDescription(),
                            v.getLatitude(), v.getLongitude(), dist, v.getTimezone(), v.getApprovalStatus(),
                            v.getMonitoringNotice(), v.isSyntheticData(), res);
                })
                .filter(v -> radiusKm == null || v.distanceKm() == null || v.distanceKm() <= radiusKm)
                .filter(v -> sportFormatId == null || v.resources().stream().anyMatch(r -> r.sportFormatIds().contains(sportFormatId)))
                .filter(v -> maxPricePaise == null || v.resources().stream().anyMatch(r -> r.basePricePerHourPaise() <= maxPricePaise))
                .sorted(Comparator.comparing(v -> v.distanceKm() == null ? 0.0 : v.distanceKm()))
                .toList();
    }

    @GetMapping("/venues/{venueId}")
    public PublicVenueDto getPublic(@PathVariable UUID venueId) {
        Venue v = access.requireVenue(venueId);
        if (!"APPROVED".equals(v.getApprovalStatus())) {
            var me = CurrentUser.getOptional().orElse(null);
            if (me == null || (!v.getOwnerUserId().equals(me.userId()) && !me.isAdmin())) {
                throw ApiException.notFound("VENUE_NOT_FOUND", "Venue not found");
            }
        }
        List<ResourceDto> res = resourceRepo.findByVenueIdAndActiveTrue(v.getId()).stream().map(this::toResourceDto).toList();
        return new PublicVenueDto(v.getId(), v.getName(), v.getDistrictId(), v.getAreaLabel(),
                v.getAddressPublic(), v.getContactPreference(), v.getDescription(),
                v.getLatitude(), v.getLongitude(), null, v.getTimezone(), v.getApprovalStatus(),
                v.getMonitoringNotice(), v.isSyntheticData(), res);
    }

    @GetMapping("/venues/{venueId}/availability")
    public List<ResourceAvailabilityDto> availability(
            @PathVariable UUID venueId,
            @RequestParam(required = false) String date
    ) {
        Venue v = access.requireVenue(venueId);
        if (!"APPROVED".equals(v.getApprovalStatus())) {
            throw ApiException.notFound("VENUE_NOT_FOUND", "Venue not found");
        }
        ZoneId zone = ZoneId.of(v.getTimezone());
        LocalDate day = (date == null || date.isBlank()) ? LocalDate.now(clock.withZone(zone)) : LocalDate.parse(date);
        Instant dayStart = day.atStartOfDay(zone).toInstant();
        Instant dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant();
        return resourceRepo.findByVenueIdAndActiveTrue(venueId).stream().map(r -> {
            List<BusyIntervalDto> busy = jdbc.query(
                    "SELECT allocation_status, start_at, end_at FROM booking_allocations " +
                    "WHERE resource_id = ? AND allocation_status <> 'RELEASED' AND start_at < ? AND end_at > ? ORDER BY start_at",
                    (rs, i) -> new BusyIntervalDto(rs.getString("allocation_status"),
                            rs.getTimestamp("start_at").toInstant().toString(),
                            rs.getTimestamp("end_at").toInstant().toString()),
                    r.getId(), java.sql.Timestamp.from(dayEnd), java.sql.Timestamp.from(dayStart)
            );
            return new ResourceAvailabilityDto(r.getId(), r.getName(), r.getBasePricePerHourPaise(), r.getSlotDurationMin(), busy);
        }).toList();
    }

    @GetMapping("/owner/venues")
    public List<PublicVenueDto> myManagedVenues() {
        var me = CurrentUser.require();
        return access.accessibleVenueIdsForOwnerDashboard(me.userId()).stream()
                .map(id -> {
                    Venue v = access.requireVenue(id);
                    List<ResourceDto> res = resourceRepo.findByVenueIdAndActiveTrue(v.getId()).stream().map(this::toResourceDto).toList();
                    return new PublicVenueDto(v.getId(), v.getName(), v.getDistrictId(), v.getAreaLabel(),
                            v.getAddressPublic(), v.getContactPreference(), v.getDescription(),
                            v.getLatitude(), v.getLongitude(), null, v.getTimezone(), v.getApprovalStatus(),
                            v.getMonitoringNotice(), v.isSyntheticData(), res);
                }).toList();
    }

    /** Owner onboarding creates a PENDING venue request; PLATFORM_ADMIN approval is required before public discovery. */
    @PostMapping("/owner/venues")
    @Transactional
    public ResponseEntity<PublicVenueDto> requestVenue(@Valid @RequestBody CreateVenueRequest req) {
        var me = CurrentUser.require();
        if (!me.hasRole("VENUE_OWNER")) {
            throw ApiException.forbidden("OWNER_ROLE_REQUIRED", "Only venue owner accounts can submit venue onboarding requests");
        }
        Instant now = clock.instant();
        Venue v = venueRepo.save(new Venue(UUID.randomUUID(), me.userId(), req.name().trim(), req.districtId(),
                req.areaLabel().trim(), req.addressPublic().trim(), req.contactPreference(), req.description(),
                req.latitude(), req.longitude(), "PENDING", false, now));
        audit.record(me.userId(), "VENUE_REQUEST_CREATED", "VENUE", v.getId(), v.getId(), null, Map.of("name", v.getName()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new PublicVenueDto(
                v.getId(), v.getName(), v.getDistrictId(), v.getAreaLabel(), v.getAddressPublic(),
                v.getContactPreference(), v.getDescription(), v.getLatitude(), v.getLongitude(), null,
                v.getTimezone(), v.getApprovalStatus(), v.getMonitoringNotice(), v.isSyntheticData(), List.of()));
    }

    @PostMapping("/owner/venues/{venueId}/resources")
    @Transactional
    public ResponseEntity<ResourceDto> addResource(@PathVariable UUID venueId, @Valid @RequestBody CreateResourceRequest req) {
        var me = CurrentUser.require();
        access.requireOwner(venueId, me.userId());
        Instant now = clock.instant();
        Resource r = resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(), venueId, req.name().trim(),
                req.surfaceType(), req.capacityPlayers(), req.basePricePerHourPaise(),
                req.slotDurationMin() != null ? req.slotDurationMin() : 60,
                req.cancellationCutoffHours() != null ? req.cancellationCutoffHours() : 24,
                req.cancellationPolicyText() != null ? req.cancellationPolicyText() : "Cancel before cutoff for full direct reconciliation.",
                now));
        if (req.sportFormatIds() != null) {
            for (UUID fmtId : req.sportFormatIds()) {
                jdbc.update("INSERT IGNORE INTO resource_sport_formats (resource_id, sport_format_id) VALUES (?, ?)", r.getId(), fmtId);
            }
        }
        audit.record(me.userId(), "RESOURCE_CREATED", "RESOURCE", r.getId(), venueId, null, Map.of("name", r.getName()));
        return ResponseEntity.status(HttpStatus.CREATED).body(toResourceDto(r));
    }

    @PostMapping("/owner/venues/{venueId}/resources/{resourceId}/blocks")
    @Transactional
    public ResponseEntity<Map<String, Object>> createBlock(@PathVariable UUID venueId, @PathVariable UUID resourceId,
                                                           @Valid @RequestBody CreateBlockRequest req) {
        var me = CurrentUser.require();
        access.requireScheduleManager(venueId, me.userId());
        Resource r = resourceRepo.findByIdForUpdate(resourceId)
                .orElseThrow(() -> ApiException.notFound("RESOURCE_NOT_FOUND", "Resource not found"));
        if (!r.getVenueId().equals(venueId)) {
            throw ApiException.notFound("RESOURCE_NOT_FOUND", "Resource does not belong to venue");
        }
        Instant start = Instant.parse(req.startAt());
        Instant end = Instant.parse(req.endAt());
        if (!end.isAfter(start)) {
            throw ApiException.badRequest("INVALID_RANGE", "endAt must be after startAt");
        }
        String blockType = req.blockType().toUpperCase();
        String allocStatus = "MAINTENANCE".equals(blockType) ? "MAINTENANCE" : "MANUAL_BLOCK";
        // Locking current read (FOR UPDATE) avoids InnoDB REPEATABLE READ stale snapshot reads.
        List<UUID> overlaps = jdbc.queryForList(
                "SELECT id FROM booking_allocations " +
                "WHERE resource_id = ? AND allocation_status IN ('HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'MANUAL_BLOCK', 'MAINTENANCE') " +
                "AND start_at < ? AND end_at > ? LIMIT 1 FOR UPDATE",
                UUID.class, resourceId, java.sql.Timestamp.from(end), java.sql.Timestamp.from(start)
        );
        if (!overlaps.isEmpty()) {
            throw ApiException.conflict("SLOT_ALREADY_ALLOCATED",
                    "Selected time interval overlaps an existing booking, hold, or maintenance block");
        }
        ResourceBlock block = blockRepo.saveAndFlush(new ResourceBlock(resourceId, blockType, req.reason(), start, end, me.userId(), clock.instant()));
        // Insert into booking_allocations (guarded by resource FOR UPDATE lock + MySQL overlap triggers)
        jdbc.update("INSERT INTO booking_allocations (id, resource_id, resource_block_id, allocation_status, start_at, end_at, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), resourceId, block.getId(), allocStatus,
                java.sql.Timestamp.from(start), java.sql.Timestamp.from(end), java.sql.Timestamp.from(clock.instant()));
        audit.record(me.userId(), "RESOURCE_BLOCK_CREATED", "RESOURCE_BLOCK", block.getId(), venueId, null,
                Map.of("blockType", blockType, "startAt", start.toString(), "endAt", end.toString()));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", block.getId(), "status", allocStatus));
    }

    @GetMapping("/owner/venues/{venueId}/staff")
    public List<StaffDto> listStaff(@PathVariable UUID venueId) {
        var me = CurrentUser.require();
        access.requireOwner(venueId, me.userId());
        return staffRepo.findByVenueId(venueId).stream().map(this::toStaffDto).toList();
    }

    @PostMapping("/owner/venues/{venueId}/staff")
    @Transactional
    public ResponseEntity<StaffDto> addStaff(@PathVariable UUID venueId, @Valid @RequestBody StaffRequest req) {
        var me = CurrentUser.require();
        access.requireOwner(venueId, me.userId());
        Instant now = clock.instant();
        Instant expires = req.expiresAt() != null ? Instant.parse(req.expiresAt()) : now.plusSeconds(90 * 86400L);
        VenueStaff staff = staffRepo.findByVenueIdAndUserId(venueId, req.userId()).orElse(null);
        if (staff == null) {
            staff = new VenueStaff(venueId, req.userId(), req.staffLabel() != null ? req.staffLabel() : "Booking Staff",
                    req.canManageBookings(), req.canManageSchedule(), req.canViewSecurity(),
                    req.canManageSecurity(), req.canViewEvidence(), me.userId(), expires, now);
        } else {
            staff.updatePermissions(req.canManageBookings(), req.canManageSchedule(), req.canViewSecurity(),
                    req.canManageSecurity(), req.canViewEvidence(), now);
        }
        staff = staffRepo.save(staff);
        audit.record(me.userId(), "VENUE_STAFF_UPDATED", "VENUE_STAFF", staff.getId(), venueId, null,
                Map.of("staffUserId", req.userId().toString(), "viewSecurity", req.canViewSecurity(), "viewEvidence", req.canViewEvidence()));
        return ResponseEntity.status(HttpStatus.CREATED).body(toStaffDto(staff));
    }

    @PutMapping("/owner/venues/{venueId}/staff/{staffUserId}")
    @Transactional
    public StaffDto updateStaff(@PathVariable UUID venueId, @PathVariable UUID staffUserId, @Valid @RequestBody StaffRequest req) {
        var me = CurrentUser.require();
        access.requireOwner(venueId, me.userId());
        VenueStaff s = staffRepo.findByVenueIdAndUserId(venueId, staffUserId)
                .orElseThrow(() -> ApiException.notFound("STAFF_NOT_FOUND", "Staff record not found"));
        s.updatePermissions(req.canManageBookings(), req.canManageSchedule(), req.canViewSecurity(),
                req.canManageSecurity(), req.canViewEvidence(), clock.instant());
        return toStaffDto(staffRepo.save(s));
    }

    @DeleteMapping("/owner/venues/{venueId}/staff/{staffUserId}")
    @Transactional
    public Map<String, String> revokeStaff(@PathVariable UUID venueId, @PathVariable UUID staffUserId) {
        var me = CurrentUser.require();
        access.requireOwner(venueId, me.userId());
        VenueStaff s = staffRepo.findByVenueIdAndUserId(venueId, staffUserId)
                .orElseThrow(() -> ApiException.notFound("STAFF_NOT_FOUND", "Staff record not found"));
        s.revoke(clock.instant());
        staffRepo.save(s);
        audit.record(me.userId(), "VENUE_STAFF_REVOKED", "VENUE_STAFF", s.getId(), venueId, null,
                Map.of("staffUserId", staffUserId.toString()));
        return Map.of("status", "revoked");
    }

    private ResourceDto toResourceDto(Resource r) {
        List<UUID> fmtIds = jdbc.queryForList("SELECT sport_format_id FROM resource_sport_formats WHERE resource_id = ?", UUID.class, r.getId());
        return new ResourceDto(r.getId(), r.getVenueId(), r.getName(), r.getSurfaceType(), r.getTimezone(),
                r.getCapacityPlayers(), r.getBasePricePerHourPaise(), r.getSlotDurationMin(),
                r.getCancellationCutoffHours(), r.getCancellationPolicyText(), fmtIds);
    }

    private StaffDto toStaffDto(VenueStaff s) {
        String name = jdbc.queryForList("SELECT display_name FROM users WHERE id = ?", String.class, s.getUserId())
                .stream().findFirst().orElse("Unknown");
        return new StaffDto(s.getId(), s.getVenueId(), s.getUserId(), name, s.getStaffLabel(),
                s.isCanManageBookings(), s.isCanManageSchedule(), s.isCanViewSecurity(),
                s.isCanManageSecurity(), s.isCanViewEvidence(), s.getInviteStatus(),
                s.getExpiresAt() != null ? s.getExpiresAt().toString() : null);
    }

    public record ResourceDto(UUID id, UUID venueId, String name, String surfaceType, String timezone, int capacityPlayers,
                              long basePricePerHourPaise, int slotDurationMin, int cancellationCutoffHours,
                              String cancellationPolicyText, List<UUID> sportFormatIds) {}
    public record PublicVenueDto(UUID id, String name, UUID districtId, String areaLabel, String addressPublic,
                                 String contactPreference, String description, double latitude, double longitude,
                                 Double distanceKm, String timezone, String approvalStatus, String monitoringNotice,
                                 boolean syntheticData, List<ResourceDto> resources) {}
    public record BusyIntervalDto(String status, String startAt, String endAt) {}
    public record ResourceAvailabilityDto(UUID resourceId, String resourceName, long basePricePerHourPaise, int slotDurationMin, List<BusyIntervalDto> busyIntervals) {}
    public record CreateVenueRequest(@NotBlank String name, @NotNull UUID districtId, @NotBlank String areaLabel,
                                     @NotBlank String addressPublic, String contactPreference, String description,
                                     double latitude, double longitude) {}
    public record CreateResourceRequest(@NotBlank String name, String surfaceType, int capacityPlayers,
                                        @PositiveOrZero long basePricePerHourPaise, Integer slotDurationMin,
                                        Integer cancellationCutoffHours, String cancellationPolicyText,
                                        List<UUID> sportFormatIds) {}
    public record CreateBlockRequest(@NotBlank String blockType, @NotBlank String reason, @NotBlank String startAt, @NotBlank String endAt) {}
    public record StaffRequest(@NotNull UUID userId, String staffLabel, boolean canManageBookings, boolean canManageSchedule,
                               boolean canViewSecurity, boolean canManageSecurity, boolean canViewEvidence, String expiresAt) {}
    public record StaffDto(UUID id, UUID venueId, UUID userId, String displayName, String staffLabel,
                           boolean canManageBookings, boolean canManageSchedule, boolean canViewSecurity,
                           boolean canManageSecurity, boolean canViewEvidence, String status, String expiresAt) {}
}
