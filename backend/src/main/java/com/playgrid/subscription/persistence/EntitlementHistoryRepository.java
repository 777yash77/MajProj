package com.playgrid.subscription.persistence;

import com.playgrid.subscription.domain.EntitlementHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntitlementHistoryRepository extends JpaRepository<EntitlementHistory, UUID> {
    List<EntitlementHistory> findByScopeTypeAndScopeIdOrderByCreatedAtDesc(String scopeType, UUID scopeId);
}
