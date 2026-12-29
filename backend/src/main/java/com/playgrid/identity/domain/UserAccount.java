package com.playgrid.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class UserAccount {
    @Id private UUID id;
    @Column(name = "public_player_id", nullable = false, unique = true, length = 32) private String publicPlayerId;
    @Column(nullable = false, unique = true, length = 255) private String email;
    @Column(name = "password_hash", nullable = false, length = 255) private String passwordHash;
    @Column(name = "display_name", nullable = false, length = 120) private String displayName;
    @Column(name = "phone_masked", length = 32) private String phoneMasked;
    @Column(name = "adult_confirmed", nullable = false) private boolean adultConfirmed;
    @Column(nullable = false) private boolean enabled;
    @Column(name = "suspended_reason", columnDefinition = "text") private String suspendedReason;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected UserAccount() {}

    public UserAccount(UUID id, String publicPlayerId, String email, String passwordHash,
                       String displayName, boolean adultConfirmed, Instant now) {
        this.id = id;
        this.publicPlayerId = publicPlayerId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.adultConfirmed = adultConfirmed;
        this.enabled = true;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getPublicPlayerId() { return publicPlayerId; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getDisplayName() { return displayName; }
    public String getPhoneMasked() { return phoneMasked; }
    public boolean isAdultConfirmed() { return adultConfirmed; }
    public boolean isEnabled() { return enabled; }
    public String getSuspendedReason() { return suspendedReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setDisplayName(String displayName, Instant now) {
        this.displayName = displayName;
        this.updatedAt = now;
    }

    public void setPasswordHash(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    public void setEnabled(boolean enabled, String reason, Instant now) {
        this.enabled = enabled;
        this.suspendedReason = reason;
        this.updatedAt = now;
    }
}
