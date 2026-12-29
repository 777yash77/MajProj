package com.playgrid.venue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resources")
public class Resource {
    @Id private UUID id;
    @Column(name = "venue_id", nullable = false) private UUID venueId;
    @Column(nullable = false, length = 100) private String name;
    @Column(name = "surface_type", length = 60) private String surfaceType;
    @Column(nullable = false, length = 50) private String timezone;
    @Column(name = "capacity_players", nullable = false) private int capacityPlayers;
    @Column(name = "base_price_per_hour_paise", nullable = false) private long basePricePerHourPaise;
    @Column(name = "slot_duration_min", nullable = false) private int slotDurationMin;
    @Column(name = "cancellation_cutoff_hours", nullable = false) private int cancellationCutoffHours;
    @Column(name = "cancellation_policy_text", nullable = false, columnDefinition = "text") private String cancellationPolicyText;
    @Column(nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Resource() {}

    public Resource(UUID id, UUID venueId, String name, String surfaceType, int capacityPlayers,
                    long basePricePerHourPaise, int slotDurationMin, int cancellationCutoffHours,
                    String cancellationPolicyText, Instant now) {
        this.id = id; this.venueId = venueId; this.name = name; this.surfaceType = surfaceType;
        this.timezone = "Asia/Kolkata"; this.capacityPlayers = capacityPlayers;
        this.basePricePerHourPaise = basePricePerHourPaise; this.slotDurationMin = slotDurationMin;
        this.cancellationCutoffHours = cancellationCutoffHours;
        this.cancellationPolicyText = cancellationPolicyText;
        this.active = true; this.createdAt = now; this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getVenueId() { return venueId; }
    public String getName() { return name; }
    public String getSurfaceType() { return surfaceType; }
    public String getTimezone() { return timezone; }
    public int getCapacityPlayers() { return capacityPlayers; }
    public long getBasePricePerHourPaise() { return basePricePerHourPaise; }
    public int getSlotDurationMin() { return slotDurationMin; }
    public int getCancellationCutoffHours() { return cancellationCutoffHours; }
    public String getCancellationPolicyText() { return cancellationPolicyText; }
    public boolean isActive() { return active; }
}
