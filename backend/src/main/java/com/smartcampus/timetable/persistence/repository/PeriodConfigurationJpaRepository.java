package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PeriodConfigurationJpaRepository extends JpaRepository<PeriodConfigurationEntity, UUID> {

    List<PeriodConfigurationEntity> findAllByOrderByDisplayOrderAsc();

    List<PeriodConfigurationEntity> findByActiveTrueOrderByDisplayOrderAsc();

    Optional<PeriodConfigurationEntity> findByPeriodNumber(int periodNumber);

    boolean existsByPeriodNumber(int periodNumber);
}
