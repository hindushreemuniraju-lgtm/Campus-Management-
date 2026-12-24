package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.domain.TimetableAliasType;
import com.smartcampus.timetable.persistence.entity.TimetableAliasEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimetableAliasJpaRepository extends JpaRepository<TimetableAliasEntity, UUID> {
    List<TimetableAliasEntity> findByActiveTrueOrderByAliasTypeAscAliasTextAsc();
    Optional<TimetableAliasEntity> findByAliasTypeAndNormalizedAliasAndDepartmentIdAndActiveTrue(
            TimetableAliasType aliasType,
            String normalizedAlias,
            UUID departmentId
    );
    Optional<TimetableAliasEntity> findByAliasTypeAndNormalizedAliasAndDepartmentIdIsNullAndActiveTrue(
            TimetableAliasType aliasType,
            String normalizedAlias
    );
}
