package com.playgrid.team.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "teams")
public class Team {
    @Id private UUID id;
    @Column(name = "public_team_id", nullable = false, unique = true, length = 32) private String publicTeamId;
    @Column(nullable = false, length = 140) private String name;
    @Column(name = "sport_format_id", nullable = false) private UUID sportFormatId;
    @Column(name = "district_id", nullable = false) private UUID districtId;
    @Column(name = "club_id") private UUID clubId;
    @Column(name = "captain_user_id", nullable = false) private UUID captainUserId;
    @Column(name = "logo_url", length = 500) private String logoUrl;
    @Column(columnDefinition = "text") private String bio;
    @Column(name = "recruitment_open", nullable = false) private boolean recruitmentOpen;
    @Column(name = "elo_rating", nullable = false) private int eloRating;
    @Column(nullable = false, length = 30) private String status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Team() {}

    public Team(UUID id, String publicTeamId, String name, UUID sportFormatId, UUID districtId,
                UUID clubId, UUID captainUserId, String bio, int initialElo, Instant now) {
        this.id = id; this.publicTeamId = publicTeamId; this.name = name;
        this.sportFormatId = sportFormatId; this.districtId = districtId;
        this.clubId = clubId; this.captainUserId = captainUserId; this.bio = bio;
        this.recruitmentOpen = true; this.eloRating = initialElo;
        this.status = "ACTIVE"; this.createdAt = now; this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getPublicTeamId() { return publicTeamId; }
    public String getName() { return name; }
    public UUID getSportFormatId() { return sportFormatId; }
    public UUID getDistrictId() { return districtId; }
    public UUID getClubId() { return clubId; }
    public UUID getCaptainUserId() { return captainUserId; }
    public String getLogoUrl() { return logoUrl; }
    public String getBio() { return bio; }
    public boolean isRecruitmentOpen() { return recruitmentOpen; }
    public int getEloRating() { return eloRating; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }

    public void setCaptain(UUID newCaptainUserId, Instant now) {
        this.captainUserId = newCaptainUserId;
        this.updatedAt = now;
    }

    public void setClubId(UUID clubId, Instant now) {
        this.clubId = clubId;
        this.updatedAt = now;
    }

    public void setEloRating(int eloRating, Instant now) {
        this.eloRating = eloRating;
        this.updatedAt = now;
    }

    public void setStatus(String status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }

    public void updateDetails(String name, String bio, Boolean recruitmentOpen, Instant now) {
        if (name != null && !name.isBlank()) this.name = name.trim();
        if (bio != null) this.bio = bio;
        if (recruitmentOpen != null) this.recruitmentOpen = recruitmentOpen;
        this.updatedAt = now;
    }
}
