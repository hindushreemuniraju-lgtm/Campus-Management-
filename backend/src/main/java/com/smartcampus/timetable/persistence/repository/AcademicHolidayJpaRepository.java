package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.persistence.entity.AcademicHolidayEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicHolidayJpaRepository extends JpaRepository<AcademicHolidayEntity, UUID> {
    boolean existsByHolidayDateAndActiveTrue(LocalDate date);
    List<AcademicHolidayEntity> findByActiveTrueOrderByHolidayDateAsc();
}
