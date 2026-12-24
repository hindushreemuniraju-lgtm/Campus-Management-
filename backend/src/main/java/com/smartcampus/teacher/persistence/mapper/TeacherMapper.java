package com.smartcampus.teacher.persistence.mapper;

import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.teacher.domain.Teacher;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import org.springframework.stereotype.Component;

/**
 * Maps between {@link Teacher} domain models and {@link TeacherEntity}.
 */
@Component
public class TeacherMapper {

    public TeacherEntity toEntity(Teacher domain, DepartmentEntity department) {
        return new TeacherEntity(
                domain.getId(),
                domain.getFacultyId(),
                domain.getFirstName(),
                domain.getLastName(),
                domain.getEmail(),
                domain.getMobileNumber(),
                department,
                domain.getDesignation(),
                domain.getStatus()
        );
    }

    public Teacher toDomain(TeacherEntity entity) {
        return new Teacher(
                entity.getId(),
                entity.getFacultyId(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getEmail(),
                entity.getMobileNumber(),
                entity.getDepartment().getCode(),
                entity.getDesignation(),
                entity.getTeacherStatus()
        );
    }
}
