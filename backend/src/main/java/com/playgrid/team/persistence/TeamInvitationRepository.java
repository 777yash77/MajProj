package com.playgrid.team.persistence;

import com.playgrid.team.domain.TeamInvitation;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamInvitationRepository extends JpaRepository<TeamInvitation, UUID> {
    List<TeamInvitation> findByTeamIdOrderByCreatedAtDesc(UUID teamId);
    List<TeamInvitation> findByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, String status);
}
