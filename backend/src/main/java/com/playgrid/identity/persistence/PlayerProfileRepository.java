package com.playgrid.identity.persistence;

import com.playgrid.identity.domain.PlayerProfile;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlayerProfileRepository extends JpaRepository<PlayerProfile, UUID> {
    @Query("SELECT p FROM PlayerProfile p WHERE (:districtId IS NULL OR p.districtId = :districtId) " +
           "AND (:recruitmentOnly = false OR p.recruitmentOpen = true)")
    Page<PlayerProfile> search(@Param("districtId") UUID districtId,
                               @Param("recruitmentOnly") boolean recruitmentOnly,
                               Pageable pageable);
}
