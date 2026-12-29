package com.playgrid.venue.application;

import com.playgrid.shared.error.ApiException;
import com.playgrid.venue.domain.Venue;
import com.playgrid.venue.domain.VenueStaff;
import com.playgrid.venue.persistence.VenueRepository;
import com.playgrid.venue.persistence.VenueStaffRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Single authoritative object-level authorization service for venues, bookings, staff, and VenueGuard security.
 * Ordinary booking staff have NO default security or evidence access.
 * PLATFORM_ADMIN does NOT get implicit raw CCTV media/incident access.
 */
@Service
public class VenueAccessService {
    private final VenueRepository venueRepo;
    private final VenueStaffRepository staffRepo;
    private final Clock clock;

    public VenueAccessService(VenueRepository venueRepo, VenueStaffRepository staffRepo, Clock clock) {
        this.venueRepo = venueRepo;
        this.staffRepo = staffRepo;
        this.clock = clock;
    }

    public Venue requireVenue(UUID venueId) {
        return venueRepo.findById(venueId)
                .orElseThrow(() -> ApiException.notFound("VENUE_NOT_FOUND", "Venue not found"));
    }

    public boolean isOwner(UUID venueId, UUID userId) {
        return venueRepo.findById(venueId).map(v -> v.getOwnerUserId().equals(userId)).orElse(false);
    }

    public Venue requireOwner(UUID venueId, UUID userId) {
        Venue v = requireVenue(venueId);
        if (!v.getOwnerUserId().equals(userId)) {
            throw ApiException.forbidden("VENUE_OWNER_REQUIRED", "Only the venue owner can perform this action");
        }
        return v;
    }

    public Venue requireBookingManager(UUID venueId, UUID userId) {
        Venue v = requireVenue(venueId);
        if (v.getOwnerUserId().equals(userId)) return v;
        if (activeStaff(venueId, userId).map(VenueStaff::isCanManageBookings).orElse(false)) return v;
        throw ApiException.forbidden("VENUE_BOOKING_ACCESS_DENIED", "You do not have booking management access for this venue");
    }

    public Venue requireScheduleManager(UUID venueId, UUID userId) {
        Venue v = requireVenue(venueId);
        if (v.getOwnerUserId().equals(userId)) return v;
        if (activeStaff(venueId, userId).map(VenueStaff::isCanManageSchedule).orElse(false)) return v;
        throw ApiException.forbidden("VENUE_SCHEDULE_ACCESS_DENIED", "You do not have schedule management access for this venue");
    }

    public Venue requireSecurityViewer(UUID venueId, UUID userId) {
        Venue v = requireVenue(venueId);
        if (v.getOwnerUserId().equals(userId)) return v;
        if (activeStaff(venueId, userId).map(s -> s.isCanViewSecurity() || s.isCanManageSecurity()).orElse(false)) return v;
        throw ApiException.forbidden("SECURITY_ACCESS_DENIED", "You are not authorized to view security alerts for this venue");
    }

    public Venue requireSecurityManager(UUID venueId, UUID userId) {
        Venue v = requireVenue(venueId);
        if (v.getOwnerUserId().equals(userId)) return v;
        if (activeStaff(venueId, userId).map(VenueStaff::isCanManageSecurity).orElse(false)) return v;
        throw ApiException.forbidden("SECURITY_MANAGE_DENIED", "You are not authorized to manage security settings for this venue");
    }

    public Venue requireEvidenceViewer(UUID venueId, UUID userId) {
        Venue v = requireVenue(venueId);
        if (v.getOwnerUserId().equals(userId)) return v;
        if (activeStaff(venueId, userId).map(VenueStaff::isCanViewEvidence).orElse(false)) return v;
        throw ApiException.forbidden("EVIDENCE_ACCESS_DENIED", "You are not authorized to access security evidence for this venue");
    }

    public List<UUID> securityRecipientUserIds(UUID venueId) {
        Venue v = requireVenue(venueId);
        Instant now = clock.instant();
        List<UUID> ids = new java.util.ArrayList<>();
        ids.add(v.getOwnerUserId());
        for (VenueStaff s : staffRepo.findByVenueId(venueId)) {
            if (s.isActiveAt(now) && (s.isCanViewSecurity() || s.isCanManageSecurity()) && !ids.contains(s.getUserId())) {
                ids.add(s.getUserId());
            }
        }
        return ids;
    }

    public List<UUID> accessibleVenueIdsForSecurity(UUID userId) {
        Instant now = clock.instant();
        List<UUID> ids = new java.util.ArrayList<>();
        venueRepo.findByOwnerUserId(userId).forEach(v -> ids.add(v.getId()));
        staffRepo.findByUserId(userId).stream()
                .filter(s -> s.isActiveAt(now) && (s.isCanViewSecurity() || s.isCanManageSecurity()))
                .forEach(s -> { if (!ids.contains(s.getVenueId())) ids.add(s.getVenueId()); });
        return ids;
    }

    public List<UUID> accessibleVenueIdsForOwnerDashboard(UUID userId) {
        Instant now = clock.instant();
        List<UUID> ids = new java.util.ArrayList<>();
        venueRepo.findByOwnerUserId(userId).forEach(v -> ids.add(v.getId()));
        staffRepo.findByUserId(userId).stream()
                .filter(s -> s.isActiveAt(now) && (s.isCanManageBookings() || s.isCanManageSchedule() || s.isCanViewSecurity()))
                .forEach(s -> { if (!ids.contains(s.getVenueId())) ids.add(s.getVenueId()); });
        return ids;
    }

    private java.util.Optional<VenueStaff> activeStaff(UUID venueId, UUID userId) {
        Instant now = clock.instant();
        return staffRepo.findByVenueIdAndUserId(venueId, userId).filter(s -> s.isActiveAt(now));
    }
}
