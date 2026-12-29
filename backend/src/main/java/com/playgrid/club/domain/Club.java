package com.playgrid.club.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "clubs")
public class Club {
    @Id private UUID id;
    @Column(name = "public_club_id", nullable = false, unique = true, length = 32) private String publicClubId;
    @Column(nullable = false, length = 140) private String name;
    @Column(name = "district_id") private UUID districtId;
    @Column(columnDefinition = "text") private String description;
    @Column(name = "logo_url", length = 500) private String logoUrl;
    @Column(name = "owner_user_id", nullable = false) private UUID ownerUserId;
    @Column(name = "child_team_cap", nullable = false) private int childTeamCap;
    @Column(nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Club() {}

    public Club(UUID id, String publicClubId, String name, UUID districtId, String description,
                UUID ownerUserId, int childTeamCap, Instant now) {
        this.id = id; this.publicClubId = publicClubId; this.name = name;
        this.districtId = districtId; this.description = description;
        this.ownerUserId = ownerUserId; this.childTeamCap = childTeamCap;
        this.active = true; this.createdAt = now; this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getPublicClubId() { return publicClubId; }
    public String getName() { return name; }
    public UUID getDistrictId() { return districtId; }
    public String getDescription() { return description; }
    public String getLogoUrl() { return logoUrl; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public int getChildTeamCap() { return childTeamCap; }
    public boolean isActive() { return active; }
}
