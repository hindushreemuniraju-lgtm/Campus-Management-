package com.smartcampus.auth.persistence.entity;

import com.smartcampus.common.domain.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "roles")
public class RoleEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "name", nullable = false, unique = true, length = 30)
    private UserRole name;

    protected RoleEntity() {
    }

    public RoleEntity(UUID id, UserRole name) {
        this.id = id;
        this.name = name;
    }

    public UUID getId() {
        return id;
    }

    public UserRole getName() {
        return name;
    }
}
