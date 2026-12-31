package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.persistence.entity.ClassAdjustmentPolicyEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassAdjustmentPolicyJpaRepository extends JpaRepository<ClassAdjustmentPolicyEntity, UUID> {
}
