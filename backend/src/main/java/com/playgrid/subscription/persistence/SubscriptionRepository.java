package com.playgrid.subscription.persistence;

import com.playgrid.subscription.domain.Subscription;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {
    Optional<Subscription> findByScopeTypeAndScopeId(String scopeType, UUID scopeId);
}
