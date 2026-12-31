package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.persistence.entity.TimetableActivityPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimetableActivityPolicyJpaRepository extends JpaRepository<TimetableActivityPolicyEntity, ClassType> {
}
