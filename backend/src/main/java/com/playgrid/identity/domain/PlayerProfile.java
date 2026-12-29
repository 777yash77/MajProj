package com.playgrid.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "player_profiles")
public class PlayerProfile {
    @Id @Column(name = "user_id") private UUID userId;
    @Column(name = "avatar_url", length = 500) private String avatarUrl;
    @Column(columnDefinition = "text") private String bio;
    @Column(name = "district_id") private UUID districtId;
    @Column(name = "sports_csv", nullable = false, length = 255) private String sportsCsv;
    @Column(name = "positions_csv", nullable = false, length = 255) private String positionsCsv;
    @Column(name = "experience_band", nullable = false, length = 30) private String experienceBand;
    @Column(name = "availability_note", length = 255) private String availabilityNote;
    @Column(name = "recruitment_open", nullable = false) private boolean recruitmentOpen;
    @Column(name = "show_stats_public", nullable = false) private boolean showStatsPublic;
    @Column(name = "allow_direct_chat", nullable = false) private boolean allowDirectChat;
    @Column(name = "search_opt_in_area", length = 120) private String searchOptInArea;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected PlayerProfile() {}

    public PlayerProfile(UUID userId, UUID districtId, Instant now) {
        this.userId = userId;
        this.districtId = districtId;
        this.sportsCsv = "FOOTBALL";
        this.positionsCsv = "";
        this.experienceBand = "INTERMEDIATE";
        this.recruitmentOpen = true;
        this.showStatsPublic = true;
        this.allowDirectChat = true;
        this.updatedAt = now;
    }

    public UUID getUserId() { return userId; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getBio() { return bio; }
    public UUID getDistrictId() { return districtId; }
    public String getSportsCsv() { return sportsCsv; }
    public String getPositionsCsv() { return positionsCsv; }
    public String getExperienceBand() { return experienceBand; }
    public String getAvailabilityNote() { return availabilityNote; }
    public boolean isRecruitmentOpen() { return recruitmentOpen; }
    public boolean isShowStatsPublic() { return showStatsPublic; }
    public boolean isAllowDirectChat() { return allowDirectChat; }
    public String getSearchOptInArea() { return searchOptInArea; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(String bio, UUID districtId, String sportsCsv, String positionsCsv,
                       String experienceBand, String availabilityNote, Boolean recruitmentOpen,
                       Boolean showStatsPublic, Boolean allowDirectChat, String searchOptInArea,
                       String avatarUrl, Instant now) {
        if (bio != null) this.bio = bio;
        if (districtId != null) this.districtId = districtId;
        if (sportsCsv != null) this.sportsCsv = sportsCsv;
        if (positionsCsv != null) this.positionsCsv = positionsCsv;
        if (experienceBand != null) this.experienceBand = experienceBand;
        if (availabilityNote != null) this.availabilityNote = availabilityNote;
        if (recruitmentOpen != null) this.recruitmentOpen = recruitmentOpen;
        if (showStatsPublic != null) this.showStatsPublic = showStatsPublic;
        if (allowDirectChat != null) this.allowDirectChat = allowDirectChat;
        if (searchOptInArea != null) this.searchOptInArea = searchOptInArea;
        if (avatarUrl != null) this.avatarUrl = avatarUrl;
        this.updatedAt = now;
    }
}
