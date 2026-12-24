package com.smartcampus.subject.persistence.mapper;

import com.smartcampus.subject.domain.Subject;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import org.springframework.stereotype.Component;

/**
 * Maps between pure Java {@link Subject} domain models and {@link SubjectEntity}.
 */
@Component
public class SubjectMapper {

    public SubjectEntity toEntity(Subject domain) {
        return new SubjectEntity(
                domain.getId(),
                domain.getCode(),
                domain.getName(),
                (short) domain.getCredits(),
                domain.getType(),
                domain.isActive()
        );
    }

    public Subject toDomain(SubjectEntity entity) {
        return new Subject(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getCredits(),
                entity.getSubjectType(),
                entity.isActive()
        );
    }
}
