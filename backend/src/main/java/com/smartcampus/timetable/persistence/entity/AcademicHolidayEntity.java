package com.smartcampus.timetable.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "academic_calendar_holidays")
public class AcademicHolidayEntity {

    @Id
    private UUID id;

    @Column(name = "holiday_date", nullable = false, unique = true)
    private LocalDate holidayDate;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AcademicHolidayEntity() {
    }

    public AcademicHolidayEntity(UUID id, LocalDate holidayDate, String title, boolean active, Instant createdAt) {
        this.id = id;
        this.holidayDate = holidayDate;
        this.title = title;
        this.active = active;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public LocalDate getHolidayDate() { return holidayDate; }
    public String getTitle() { return title; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
}
