package com.playgrid.team.persistence;

import com.playgrid.team.domain.Team;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeamRepository extends JpaRepository<Team, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Team t WHERE t.id = :id")
    Optional<Team> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT t FROM Team t WHERE (:districtId IS NULL OR t.districtId = :districtId) " +
           "AND (:sportFormatId IS NULL OR t.sportFormatId = :sportFormatId) " +
           "AND t.status = 'ACTIVE'")
    Page<Team> search(@Param("districtId") UUID districtId,
                      @Param("sportFormatId") UUID sportFormatId,
                      Pageable pageable);

    List<Team> findByClubId(UUID clubId);
    List<Team> findByCaptainUserId(UUID captainUserId);
    long countByClubId(UUID clubId);
}
