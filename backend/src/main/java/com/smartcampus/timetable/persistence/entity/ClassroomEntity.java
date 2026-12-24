package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.timetable.domain.RoomType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * JPA entity mapped to {@code classrooms}.
 */
@Entity
@Table(name = "classrooms")
public class ClassroomEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "room_code", nullable = false, unique = true, length = 20)
    private String roomCode;

    @Column(name = "room_name", nullable = false, length = 120)
    private String roomName;

    @Column(name = "building", nullable = false, length = 80)
    private String building;

    @Enumerated(EnumType.STRING)
    @Column(name = "room_type", nullable = false, length = 30)
    private RoomType roomType;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected ClassroomEntity() {
    }

    public ClassroomEntity(
            UUID id,
            String roomCode,
            String roomName,
            String building,
            RoomType roomType,
            int capacity,
            boolean active
    ) {
        this.id = id;
        this.roomCode = roomCode.trim().toUpperCase();
        this.roomName = roomName.trim();
        this.building = building.trim();
        this.roomType = roomType;
        this.capacity = capacity;
        this.active = active;
    }

    public UUID getId() { return id; }
    public String getRoomCode() { return roomCode; }
    public String getRoomName() { return roomName; }
    public String getBuilding() { return building; }
    public RoomType getRoomType() { return roomType; }
    public int getCapacity() { return capacity; }
    public boolean isActive() { return active; }

    public void update(String roomName, String building, RoomType roomType, Integer capacity, Boolean active) {
        if (roomName != null && !roomName.isBlank()) this.roomName = roomName.trim();
        if (building != null && !building.isBlank()) this.building = building.trim();
        if (roomType != null) this.roomType = roomType;
        if (capacity != null && capacity > 0) this.capacity = capacity;
        if (active != null) this.active = active;
    }
}
