package com.smartcampus.department.persistence.entity;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.persistence.converter.DepartmentCodeConverter;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * JPA entity mapped to the {@code departments} table.
 */
@Entity
@Table(name = "departments")
public class DepartmentEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Convert(converter = DepartmentCodeConverter.class)
    @Column(name = "department_code", nullable = false, unique = true, length = 10)
    private DepartmentCode code;

    @Column(name = "department_name", nullable = false, length = 120)
    private String name;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected DepartmentEntity() {
    }

    public DepartmentEntity(UUID id, DepartmentCode code, String name, boolean active) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public DepartmentCode getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
