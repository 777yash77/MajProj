package com.playgrid.shared.security;

import com.playgrid.shared.error.ApiException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentUser {
    private CurrentUser() {}

    public static Optional<AuthPrincipal> getOptional() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthPrincipal p) {
            return Optional.of(p);
        }
        return Optional.empty();
    }

    public static AuthPrincipal require() {
        return getOptional().orElseThrow(() -> ApiException.unauthorized("UNAUTHENTICATED", "Authentication required"));
    }
}
