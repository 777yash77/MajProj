package com.playgrid.venue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "venues")
public class Venue {
    @Id private UUID id;
    @Column(name = "owner_user_id", nullable = false) private UUID ownerUserId;
    @Column(nullable = false, length = 160) private String name;
    @Column(name = "district_id", nullable = false) private UUID districtId;
    @Column(name = "area_label", nullable = false, length = 120) private String areaLabel;
    @Column(name = "address_public", nullable = false, length = 300) private String addressPublic;
    @Column(name = "contact_preference", length = 120) private String contactPreference;
    @Column(columnDefinition = "text") private String description;
    @Column(nullable = false) private double latitude;
    @Column(nullable = false) private double longitude;
    @Column(nullable = false, length = 50) private String timezone;
    @Column(name = "approval_status", nullable = false, length = 25) private String approvalStatus;
    @Column(name = "approved_by_user_id") private UUID approvedByUserId;
    @Column(name = "approved_at") private Instant approvedAt;
    @Column(name = "approval_note", columnDefinition = "text") private String approvalNote;
    @Column(name = "amenities_json", nullable = false, columnDefinition = "text") private String amenitiesJson;
    @Column(name = "public_images_json", nullable = false, columnDefinition = "text") private String publicImagesJson;
    @Column(name = "monitoring_notice", columnDefinition = "text") private String monitoringNotice;
    @Column(name = "synthetic_data", nullable = false) private boolean syntheticData;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Venue() {}

    public Venue(UUID id, UUID ownerUserId, String name, UUID districtId, String areaLabel,
                 String addressPublic, String contactPreference, String description,
                 double latitude, double longitude, String approvalStatus, boolean syntheticData, Instant now) {
        this.id = id; this.ownerUserId = ownerUserId; this.name = name;
        this.districtId = districtId; this.areaLabel = areaLabel; this.addressPublic = addressPublic;
        this.contactPreference = contactPreference; this.description = description;
        this.latitude = latitude; this.longitude = longitude; this.timezone = "Asia/Kolkata";
        this.approvalStatus = approvalStatus; this.amenitiesJson = "[\"Parking\",\"Drinking Water\",\"Floodlights\"]";
        this.publicImagesJson = "[]"; this.syntheticData = syntheticData;
        this.createdAt = now; this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public String getName() { return name; }
    public UUID getDistrictId() { return districtId; }
    public String getAreaLabel() { return areaLabel; }
    public String getAddressPublic() { return addressPublic; }
    public String getContactPreference() { return contactPreference; }
    public String getDescription() { return description; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getTimezone() { return timezone; }
    public String getApprovalStatus() { return approvalStatus; }
    public String getMonitoringNotice() { return monitoringNotice; }
    public boolean isSyntheticData() { return syntheticData; }
    public Instant getCreatedAt() { return createdAt; }

    public void setApproval(String status, UUID adminId, String note, Instant now) {
        this.approvalStatus = status;
        this.approvedByUserId = adminId;
        this.approvalNote = note;
        this.approvedAt = "APPROVED".equals(status) ? now : this.approvedAt;
        this.updatedAt = now;
    }

    public void setMonitoringNotice(String notice, Instant now) {
        this.monitoringNotice = notice;
        this.updatedAt = now;
    }
}
