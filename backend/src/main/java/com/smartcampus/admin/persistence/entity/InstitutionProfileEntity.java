package com.smartcampus.admin.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Single-row institutional metadata configured during first-time college setup.
 */
@Entity
@Table(name = "institution_profile")
public class InstitutionProfileEntity {

    public static final UUID SINGLETON_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "institution_name", nullable = false, length = 200)
    private String institutionName;

    @Column(name = "institution_code", length = 40)
    private String institutionCode;

    @Column(name = "address", length = 400)
    private String address;

    @Column(name = "contact_email", length = 160)
    private String contactEmail;

    @Column(name = "contact_phone", length = 40)
    private String contactPhone;

    @Column(name = "campus_timezone", nullable = false, length = 64)
    private String campusTimezone;

    @Column(name = "updated_by", length = 64)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InstitutionProfileEntity() {
    }

    public InstitutionProfileEntity(
            UUID id,
            String institutionName,
            String institutionCode,
            String address,
            String contactEmail,
            String contactPhone,
            String campusTimezone,
            String updatedBy,
            Instant updatedAt
    ) {
        this.id = id;
        this.institutionName = institutionName;
        this.institutionCode = institutionCode;
        this.address = address;
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
        this.campusTimezone = campusTimezone;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getInstitutionName() {
        return institutionName;
    }

    public String getInstitutionCode() {
        return institutionCode;
    }

    public String getAddress() {
        return address;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public String getCampusTimezone() {
        return campusTimezone;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void update(
            String institutionName,
            String institutionCode,
            String address,
            String contactEmail,
            String contactPhone,
            String campusTimezone,
            String updatedBy,
            Instant updatedAt
    ) {
        this.institutionName = institutionName;
        this.institutionCode = institutionCode;
        this.address = address;
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
        this.campusTimezone = campusTimezone;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }
}
