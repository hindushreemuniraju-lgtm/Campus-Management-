package com.smartcampus.department.persistence.mapper;

import com.smartcampus.department.domain.Department;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import org.springframework.stereotype.Component;

/**
 * Maps between pure Java {@link Department} domain models and {@link DepartmentEntity}.
 */
@Component
public class DepartmentMapper {

    public DepartmentEntity toEntity(Department domain) {
        return new DepartmentEntity(
                domain.getId(),
                domain.getCode(),
                domain.getName(),
                domain.isActive()
        );
    }

    public Department toDomain(DepartmentEntity entity) {
        return new Department(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.isActive()
        );
    }
}
