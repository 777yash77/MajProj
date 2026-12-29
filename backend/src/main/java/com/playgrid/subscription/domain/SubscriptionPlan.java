package com.playgrid.subscription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subscription_plans")
public class SubscriptionPlan {
    @Id private UUID id;
    @Column(nullable = false, unique = true, length = 30) private String code;
    @Column(nullable = false, length = 80) private String name;
    @Column(name = "monthly_price_paise", nullable = false) private long monthlyPricePaise;
    @Column(name = "roster_capacity", nullable = false) private int rosterCapacity;
    @Column(name = "is_club_plan", nullable = false) private boolean clubPlan;
    @Column(name = "features_json", nullable = false, columnDefinition = "text") private String featuresJson;
    @Column(nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected SubscriptionPlan() {}

    public SubscriptionPlan(UUID id, String code, String name, long monthlyPricePaise, int rosterCapacity,
                            boolean clubPlan, String featuresJson, Instant now) {
        this.id = id; this.code = code; this.name = name;
        this.monthlyPricePaise = monthlyPricePaise; this.rosterCapacity = rosterCapacity;
        this.clubPlan = clubPlan; this.featuresJson = featuresJson;
        this.active = true; this.createdAt = now;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public long getMonthlyPricePaise() { return monthlyPricePaise; }
    public int getRosterCapacity() { return rosterCapacity; }
    public boolean isClubPlan() { return clubPlan; }
    public String getFeaturesJson() { return featuresJson; }
    public boolean isActive() { return active; }
}
