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
    @Column(name = "cover_url", length = 500) private String coverUrl;
    @Column(nullable = false, length = 20) private String visibility;
    @Column(name = "reliability_score", nullable = false) private int reliabilityScore;
    @Column(columnDefinition = "text") private String bio;
    @Column(length = 140) private String tagline;
    @Column(name = "home_ground", length = 140) private String homeGround;
    @Column(name = "jersey_color", length = 40) private String jerseyColor;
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
        this.visibility = "PUBLIC"; this.reliabilityScore = 100;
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
    public String getCoverUrl() { return coverUrl; }
    public String getVisibility() { return visibility; }
    public int getReliabilityScore() { return reliabilityScore; }
    public String getBio() { return bio; }
    public String getTagline() { return tagline; }
    public String getHomeGround() { return homeGround; }
    public String getJerseyColor() { return jerseyColor; }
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

    public void setLogoUrl(String logoUrl, Instant now) {
        this.logoUrl = logoUrl;
        this.updatedAt = now;
    }

    public void setCoverUrl(String coverUrl, Instant now) {
        this.coverUrl = coverUrl;
        this.updatedAt = now;
    }

    public void setVisibility(String visibility, Instant now) {
        if (visibility != null && java.util.Set.of("PUBLIC", "MEMBERS_ONLY").contains(visibility.toUpperCase())) {
            this.visibility = visibility.toUpperCase();
            this.updatedAt = now;
        }
    }

    public void updateDetails(String name, String bio, Boolean recruitmentOpen, Instant now) {
        updateDetails(name, bio, null, null, null, recruitmentOpen, now);
    }

    public void updateDetails(String name, String bio, String tagline, String homeGround, String jerseyColor,
                              Boolean recruitmentOpen, Instant now) {
        if (name != null && !name.isBlank()) this.name = name.trim();
        if (bio != null) this.bio = bio.trim();
        if (tagline != null) this.tagline = tagline.trim();
        if (homeGround != null) this.homeGround = homeGround.trim();
        if (jerseyColor != null) this.jerseyColor = jerseyColor.trim();
        if (recruitmentOpen != null) this.recruitmentOpen = recruitmentOpen;
        this.updatedAt = now;
    }
}
