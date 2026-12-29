package com.playgrid.sport.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "districts")
public class District {
    @Id private UUID id;
    @Column(nullable = false, unique = true, length = 40) private String code;
    @Column(nullable = false, length = 100) private String name;
    @Column(name = "state_code", nullable = false, length = 20) private String stateCode;
    @Column(name = "state_name", nullable = false, length = 100) private String stateName;
    @Column(name = "country_code", nullable = false, length = 10) private String countryCode;
    @Column(name = "center_lat", nullable = false) private double centerLat;
    @Column(name = "center_lon", nullable = false) private double centerLon;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected District() {}

    public District(UUID id, String code, String name, String stateCode, String stateName,
                    String countryCode, double centerLat, double centerLon, Instant createdAt) {
        this.id = id; this.code = code; this.name = name; this.stateCode = stateCode;
        this.stateName = stateName; this.countryCode = countryCode;
        this.centerLat = centerLat; this.centerLon = centerLon; this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getStateCode() { return stateCode; }
    public String getStateName() { return stateName; }
    public String getCountryCode() { return countryCode; }
    public double getCenterLat() { return centerLat; }
    public double getCenterLon() { return centerLon; }
    public Instant getCreatedAt() { return createdAt; }
}
