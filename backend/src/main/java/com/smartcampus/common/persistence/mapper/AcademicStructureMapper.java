package com.smartcampus.common.persistence.mapper;

import com.smartcampus.common.domain.AcademicYear;
import com.smartcampus.common.domain.Section;
import com.smartcampus.common.domain.Semester;
import com.smartcampus.common.persistence.entity.AcademicPeriodEmbeddable;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import org.springframework.stereotype.Component;

/**
 * Maps between academic structure domain models and JPA entities.
 */
@Component
public class AcademicStructureMapper {

    public AcademicYearEntity toEntity(AcademicYear domain) {
        return new AcademicYearEntity(
                domain.getId(),
                domain.getLabel(),
                new AcademicPeriodEmbeddable(domain.getPeriod()),
                domain.isCurrent()
        );
    }

    public AcademicYear toDomain(AcademicYearEntity entity) {
        return new AcademicYear(
                entity.getId(),
                entity.getYearLabel(),
                entity.getPeriod().toDomain(),
                entity.isActive()
        );
    }

    public SemesterEntity toEntity(Semester domain, AcademicYearEntity yearEntity) {
        return new SemesterEntity(
                domain.getId(),
                yearEntity,
                (short) domain.getSemesterNumber(),
                new AcademicPeriodEmbeddable(domain.getPeriod()),
                true
        );
    }

    public Semester toDomain(SemesterEntity entity, int maxSemesters) {
        return new Semester(
                entity.getId(),
                entity.getAcademicYear().getId(),
                entity.getSemesterNumber(),
                entity.getPeriod().toDomain(),
                maxSemesters
        );
    }

    public SectionEntity toEntity(Section domain, DepartmentEntity dept, SemesterEntity sem) {
        return new SectionEntity(
                domain.getId(),
                dept,
                sem,
                domain.getName(),
                true
        );
    }

    public Section toDomain(SectionEntity entity) {
        return new Section(
                entity.getId(),
                entity.getDepartment().getCode(),
                entity.getSemester().getId(),
                entity.getSectionName()
        );
    }
}
