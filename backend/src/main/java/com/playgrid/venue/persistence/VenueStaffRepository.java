package com.playgrid.venue.persistence;

import com.playgrid.venue.domain.VenueStaff;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueStaffRepository extends JpaRepository<VenueStaff, UUID> {
    List<VenueStaff> findByVenueId(UUID venueId);
    List<VenueStaff> findByUserId(UUID userId);
    Optional<VenueStaff> findByVenueIdAndUserId(UUID venueId, UUID userId);
}
