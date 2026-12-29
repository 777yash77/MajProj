package com.playgrid.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_roles")
public class UserRoleEntity {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(nullable = false, length = 40) private String role;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected UserRoleEntity() {}

    public UserRoleEntity(UUID userId, String role, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.role = role;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getRole() { return role; }
    public Instant getCreatedAt() { return createdAt; }
}
