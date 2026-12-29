package com.playgrid.club.persistence;

import com.playgrid.club.domain.Club;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClubRepository extends JpaRepository<Club, UUID> {
    List<Club> findByOwnerUserId(UUID ownerUserId);
}
