package com.playgrid.identity.persistence;

import com.playgrid.identity.domain.PasswordRecoveryToken;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordRecoveryTokenRepository extends JpaRepository<PasswordRecoveryToken, UUID> {
    Optional<PasswordRecoveryToken> findByTokenHash(String tokenHash);
}
