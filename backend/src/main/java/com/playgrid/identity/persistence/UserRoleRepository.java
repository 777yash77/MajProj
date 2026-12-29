package com.playgrid.identity.persistence;

import com.playgrid.identity.domain.UserRoleEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleRepository extends JpaRepository<UserRoleEntity, UUID> {
    List<UserRoleEntity> findByUserId(UUID userId);
    boolean existsByUserIdAndRole(UUID userId, String role);
}
