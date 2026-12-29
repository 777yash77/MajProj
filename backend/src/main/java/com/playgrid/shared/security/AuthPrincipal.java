package com.playgrid.shared.security;

import java.util.Set;
import java.util.UUID;

public record AuthPrincipal(
        UUID userId,
        String email,
        String publicPlayerId,
        String displayName,
        Set<String> roles
) {
    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }

    public boolean isAdmin() {
        return hasRole("PLATFORM_ADMIN");
    }

    public boolean isModeratorOrAdmin() {
        return hasRole("PLATFORM_ADMIN") || hasRole("MODERATOR");
    }
}
