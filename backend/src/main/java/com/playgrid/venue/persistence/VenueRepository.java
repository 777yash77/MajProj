package com.playgrid.venue.persistence;

import com.playgrid.venue.domain.Venue;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueRepository extends JpaRepository<Venue, UUID> {
    List<Venue> findByApprovalStatus(String approvalStatus);
    List<Venue> findByOwnerUserId(UUID ownerUserId);
}
