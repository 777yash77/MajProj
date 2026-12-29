package com.playgrid.subscription.application;

import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.error.ApiException;
import com.playgrid.subscription.domain.EntitlementHistory;
import com.playgrid.subscription.domain.Subscription;
import com.playgrid.subscription.domain.SubscriptionPlan;
import com.playgrid.subscription.persistence.EntitlementHistoryRepository;
import com.playgrid.subscription.persistence.SubscriptionPlanRepository;
import com.playgrid.subscription.persistence.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriptionService {
    private final SubscriptionPlanRepository planRepo;
    private final SubscriptionRepository subRepo;
    private final EntitlementHistoryRepository historyRepo;
    private final AuditService audit;
    private final Clock clock;

    public SubscriptionService(SubscriptionPlanRepository planRepo, SubscriptionRepository subRepo,
                               EntitlementHistoryRepository historyRepo, AuditService audit, Clock clock) {
        this.planRepo = planRepo;
        this.subRepo = subRepo;
        this.historyRepo = historyRepo;
        this.audit = audit;
        this.clock = clock;
    }

    public List<SubscriptionPlan> listPlans() {
        return planRepo.findAll();
    }

    public SubscriptionPlan getEffectivePlan(String scopeType, UUID scopeId) {
        return subRepo.findByScopeTypeAndScopeId(scopeType, scopeId)
                .flatMap(s -> planRepo.findById(s.getPlanId()))
                .orElseGet(() -> planRepo.findByCode("CLUB".equals(scopeType) ? "CLUB" : "FREE")
                        .orElseThrow(() -> ApiException.notFound("PLAN_NOT_FOUND", "Default subscription plan missing")));
    }

    @Transactional
    public Subscription assignDefaultTeamPlan(UUID teamId, UUID actorId) {
        SubscriptionPlan free = planRepo.findByCode("FREE")
                .orElseThrow(() -> ApiException.notFound("PLAN_NOT_FOUND", "FREE plan missing"));
        Instant now = clock.instant();
        Subscription sub = subRepo.save(new Subscription("TEAM", teamId, free.getId(), actorId, now));
        historyRepo.save(new EntitlementHistory(sub.getId(), "TEAM", teamId, null, free.getCode(),
                null, free.getRosterCapacity(), actorId, "Initial Free tier assignment (TEST_DEMO)", now));
        return sub;
    }

    @Transactional
    public Subscription assignClubPlan(UUID clubId, UUID actorId) {
        SubscriptionPlan clubPlan = planRepo.findByCode("CLUB")
                .orElseThrow(() -> ApiException.notFound("PLAN_NOT_FOUND", "CLUB plan missing"));
        Instant now = clock.instant();
        Subscription sub = subRepo.save(new Subscription("CLUB", clubId, clubPlan.getId(), actorId, now));
        historyRepo.save(new EntitlementHistory(sub.getId(), "CLUB", clubId, null, clubPlan.getCode(),
                null, clubPlan.getRosterCapacity(), actorId, "Club organisation plan assignment (TEST_DEMO)", now));
        return sub;
    }

    /**
     * Test-mode upgrade/downgrade. Never charges real money and NEVER silently ejects players on downgrade.
     * Existing rosters remain intact; TeamService blocks new permanent memberships until compliant.
     */
    @Transactional
    public Subscription changePlan(String scopeType, UUID scopeId, String targetPlanCode, UUID actorId, String note) {
        SubscriptionPlan target = planRepo.findByCode(targetPlanCode.toUpperCase())
                .orElseThrow(() -> ApiException.notFound("PLAN_NOT_FOUND", "Unknown plan: " + targetPlanCode));
        if ("TEAM".equals(scopeType) && target.isClubPlan()) {
            throw ApiException.badRequest("CLUB_PLAN_WRONG_SCOPE", "CLUB plan applies to a Club organisation, not a single team");
        }
        if ("CLUB".equals(scopeType) && !target.isClubPlan()) {
            throw ApiException.badRequest("PLAN_WRONG_SCOPE", "Club scope requires the CLUB plan");
        }
        Instant now = clock.instant();
        Subscription sub = subRepo.findByScopeTypeAndScopeId(scopeType, scopeId).orElse(null);
        String fromCode = null;
        Integer oldCap = null;
        if (sub == null) {
            sub = new Subscription(scopeType, scopeId, target.getId(), actorId, now);
        } else {
            SubscriptionPlan prev = planRepo.findById(sub.getPlanId()).orElse(null);
            if (prev != null) {
                fromCode = prev.getCode();
                oldCap = prev.getRosterCapacity();
            }
            sub.changePlan(target.getId(), now);
        }
        sub = subRepo.save(sub);
        historyRepo.save(new EntitlementHistory(sub.getId(), scopeType, scopeId, fromCode, target.getCode(),
                oldCap, target.getRosterCapacity(), actorId,
                note != null ? note : "Test-mode plan change (no real billing)", now));
        audit.record(actorId, "SUBSCRIPTION_CHANGED", scopeType, scopeId,
                Map.of("fromPlan", fromCode == null ? "NONE" : fromCode, "toPlan", target.getCode(),
                        "newCapacity", target.getRosterCapacity(), "mode", "TEST_DEMO"));
        return sub;
    }

    public List<EntitlementHistory> history(String scopeType, UUID scopeId) {
        return historyRepo.findByScopeTypeAndScopeIdOrderByCreatedAtDesc(scopeType, scopeId);
    }
}
