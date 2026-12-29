package com.playgrid.team.persistence;

import com.playgrid.team.domain.TeamMembership;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeamMembershipRepository extends JpaRepository<TeamMembership, UUID> {
    List<TeamMembership> findByTeamIdOrderByJoinedAtAsc(UUID teamId);
    List<TeamMembership> findByTeamIdAndStatusOrderByJoinedAtAsc(UUID teamId, String status);
    Optional<TeamMembership> findByTeamIdAndUserIdAndStatus(UUID teamId, UUID userId, String status);
    List<TeamMembership> findByUserIdAndStatus(UUID userId, String status);

    @Query("SELECT COUNT(m) FROM TeamMembership m WHERE m.userId = :userId AND m.permanent = true AND m.status = 'ACTIVE'")
    long countActivePermanentByUser(@Param("userId") UUID userId);

    @Query("SELECT COUNT(m) FROM TeamMembership m WHERE m.teamId = :teamId AND m.permanent = true AND m.status = 'ACTIVE'")
    long countActivePermanentByTeam(@Param("teamId") UUID teamId);

    @Query("SELECT COUNT(DISTINCT m.userId) FROM TeamMembership m JOIN Team t ON t.id = m.teamId " +
           "WHERE t.clubId = :clubId AND m.permanent = true AND m.status = 'ACTIVE'")
    long countDistinctActivePermanentByClub(@Param("clubId") UUID clubId);
}
