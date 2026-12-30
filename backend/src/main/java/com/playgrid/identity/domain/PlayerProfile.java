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
    @Column(name = "cover_url", length = 500) private String coverUrl;
    @Column(length = 40, unique = true) private String username;
    @Column(columnDefinition = "text") private String bio;
    @Column(name = "district_id") private UUID districtId;
    @Column(name = "sports_csv", nullable = false, length = 255) private String sportsCsv;
    @Column(name = "positions_csv", nullable = false, length = 255) private String positionsCsv;
    @Column(name = "experience_band", nullable = false, length = 30) private String experienceBand;
    @Column(name = "availability_note", length = 255) private String availabilityNote;
    @Column(name = "recruitment_open", nullable = false) private boolean recruitmentOpen;
    @Column(name = "looking_for_team", nullable = false) private boolean lookingForTeam;
    @Column(name = "available_as_guest", nullable = false) private boolean availableAsGuest;
    @Column(name = "temp_availability", length = 80) private String tempAvailability;
    @Column(name = "profile_visibility", nullable = false, length = 20) private String profileVisibility;
    @Column(name = "social_links_json", columnDefinition = "text") private String socialLinksJson;
    @Column(name = "notification_prefs_json", columnDefinition = "text") private String notificationPrefsJson;
    @Column(name = "show_stats_public", nullable = false) private boolean showStatsPublic;
    @Column(name = "allow_direct_chat", nullable = false) private boolean allowDirectChat;
    @Column(name = "search_opt_in_area", length = 120) private String searchOptInArea;
    @Column(name = "jersey_number") private Integer jerseyNumber;
    @Column(name = "preferred_hand_foot", length = 30) private String preferredHandFoot;
    @Column(name = "profile_theme", nullable = false, length = 24) private String profileTheme;
    @Column(name = "accent_preset", nullable = false, length = 24) private String accentPreset;
    @Column(name = "profile_layout", nullable = false, length = 20) private String profileLayout;
    @Column(name = "featured_team_id") private UUID featuredTeamId;
    @Column(name = "pinned_post_id") private UUID pinnedPostId;
    @Column(name = "privacy_reviewed_at") private Instant privacyReviewedAt;
    @Column(name = "is_synthetic", nullable = false) private boolean synthetic;
    @Column(name = "is_beta_bot", nullable = false) private boolean betaBot;
    @Column(name = "seed_batch_id", length = 64) private String seedBatchId;
    @Column(name = "account_origin", nullable = false, length = 32) private String accountOrigin;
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
        this.lookingForTeam = false;
        this.availableAsGuest = false;
        this.profileVisibility = "PUBLIC";
        this.showStatsPublic = true;
        this.allowDirectChat = true;
        this.profileTheme = "CLASSIC";
        this.accentPreset = "PITCH_GREEN";
        this.profileLayout = "BALANCED";
        this.synthetic = false;
        this.betaBot = false;
        this.accountOrigin = "USER_REGISTERED";
        this.updatedAt = now;
    }

    public UUID getUserId() { return userId; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getCoverUrl() { return coverUrl; }
    public String getUsername() { return username; }
    public String getBio() { return bio; }
    public UUID getDistrictId() { return districtId; }
    public String getSportsCsv() { return sportsCsv; }
    public String getPositionsCsv() { return positionsCsv; }
    public String getExperienceBand() { return experienceBand; }
    public String getAvailabilityNote() { return availabilityNote; }
    public boolean isRecruitmentOpen() { return recruitmentOpen; }
    public boolean isLookingForTeam() { return lookingForTeam; }
    public boolean isAvailableAsGuest() { return availableAsGuest; }
    public String getTempAvailability() { return tempAvailability; }
    public String getProfileVisibility() { return profileVisibility; }
    public String getSocialLinksJson() { return socialLinksJson; }
    public String getNotificationPrefsJson() { return notificationPrefsJson; }
    public boolean isShowStatsPublic() { return showStatsPublic; }
    public boolean isAllowDirectChat() { return allowDirectChat; }
    public String getSearchOptInArea() { return searchOptInArea; }
    public Integer getJerseyNumber() { return jerseyNumber; }
    public String getPreferredHandFoot() { return preferredHandFoot; }
    public String getProfileTheme() { return profileTheme; }
    public String getAccentPreset() { return accentPreset; }
    public String getProfileLayout() { return profileLayout; }
    public UUID getFeaturedTeamId() { return featuredTeamId; }
    public UUID getPinnedPostId() { return pinnedPostId; }
    public boolean isSynthetic() { return synthetic; }
    public boolean isBetaBot() { return betaBot; }
    public String getSeedBatchId() { return seedBatchId; }
    public String getAccountOrigin() { return accountOrigin; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void updateCustomization(String theme, String accent, String layout,
                                    UUID featuredTeamId, UUID pinnedPostId,
                                    boolean clearFeaturedTeam, boolean clearPinnedPost, Instant now) {
        if (theme != null && java.util.Set.of("CLASSIC", "STADIUM", "MIDNIGHT", "MINIMAL", "COMPETITIVE", "COMMUNITY").contains(theme.toUpperCase())) {
            this.profileTheme = theme.toUpperCase();
        }
        if (accent != null && java.util.Set.of("PITCH_GREEN", "ELECTRIC_LIME", "ROYAL_BLUE", "CRIMSON", "AMBER", "SLATE").contains(accent.toUpperCase())) {
            this.accentPreset = accent.toUpperCase();
        }
        if (layout != null && java.util.Set.of("BALANCED", "COMPACT", "SHOWCASE").contains(layout.toUpperCase())) {
            this.profileLayout = layout.toUpperCase();
        }
        if (clearFeaturedTeam) this.featuredTeamId = null;
        else if (featuredTeamId != null) this.featuredTeamId = featuredTeamId;
        if (clearPinnedPost) this.pinnedPostId = null;
        else if (pinnedPostId != null) this.pinnedPostId = pinnedPostId;
        this.updatedAt = now;
    }

    public void setAvatarUrl(String avatarUrl, Instant now) {
        this.avatarUrl = avatarUrl;
        this.updatedAt = now;
    }

    public void setCoverUrl(String coverUrl, Instant now) {
        this.coverUrl = coverUrl;
        this.updatedAt = now;
    }

    public void updateExtended(String username, String profileVisibility, String socialLinksJson,
                               String notificationPrefsJson, Boolean lookingForTeam, Boolean availableAsGuest,
                               String tempAvailability, Instant now) {
        if (username != null) this.username = username.isBlank() ? null : username.trim().toLowerCase();
        if (profileVisibility != null && java.util.Set.of("PUBLIC", "PLAYERS_ONLY", "PRIVATE").contains(profileVisibility.toUpperCase())) {
            this.profileVisibility = profileVisibility.toUpperCase();
        }
        if (socialLinksJson != null) this.socialLinksJson = socialLinksJson;
        if (notificationPrefsJson != null) this.notificationPrefsJson = notificationPrefsJson;
        if (lookingForTeam != null) this.lookingForTeam = lookingForTeam;
        if (availableAsGuest != null) this.availableAsGuest = availableAsGuest;
        if (tempAvailability != null) this.tempAvailability = tempAvailability.trim();
        this.updatedAt = now;
    }

    public void update(String bio, UUID districtId, String sportsCsv, String positionsCsv,
                       String experienceBand, String availabilityNote, Boolean recruitmentOpen,
                       Boolean showStatsPublic, Boolean allowDirectChat, String searchOptInArea,
                       String avatarUrl, Instant now) {
        update(bio, districtId, sportsCsv, positionsCsv, experienceBand, availabilityNote, recruitmentOpen,
                showStatsPublic, allowDirectChat, searchOptInArea, avatarUrl, null, null, now);
    }

    public void update(String bio, UUID districtId, String sportsCsv, String positionsCsv,
                       String experienceBand, String availabilityNote, Boolean recruitmentOpen,
                       Boolean showStatsPublic, Boolean allowDirectChat, String searchOptInArea,
                       String avatarUrl, Integer jerseyNumber, String preferredHandFoot, Instant now) {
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
        if (jerseyNumber != null) this.jerseyNumber = jerseyNumber;
        if (preferredHandFoot != null) this.preferredHandFoot = preferredHandFoot.trim();
        this.updatedAt = now;
    }
}
