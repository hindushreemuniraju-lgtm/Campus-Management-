package com.smartcampus.student.persistence.mapper;

import com.smartcampus.student.domain.Student;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.validation.DefaultUsnValidationPolicy;
import com.smartcampus.student.validation.UsnValidationPolicy;
import java.time.Clock;
import org.springframework.stereotype.Component;

/**
 * Maps between {@link Student} domain models and {@link StudentEntity},
 * re-applying domain validation invariants on reconstruction.
 */
@Component
public class StudentMapper {

    private final Clock clock;
    private final UsnValidationPolicy usnValidationPolicy;

    public StudentMapper(Clock clock) {
        this.clock = clock;
        this.usnValidationPolicy = new DefaultUsnValidationPolicy();
    }

    public StudentEntity toEntity(Student domain) {
        return new StudentEntity(
                domain.getId(),
                domain.getUsn(),
                domain.getFirstName(),
                domain.getLastName(),
                domain.getDateOfBirth(),
                domain.getEmail(),
                domain.getMobileNumber(),
                domain.getStatus()
        );
    }

    public Student toDomain(StudentEntity entity) {
        return new Student(
                entity.getId(),
                entity.getUsn(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getDateOfBirth(),
                entity.getEmail(),
                entity.getMobileNumber(),
                entity.getStudentStatus(),
                usnValidationPolicy,
                clock
        );
    }
}
