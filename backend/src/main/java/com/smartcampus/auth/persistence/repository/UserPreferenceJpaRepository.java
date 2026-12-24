package com.smartcampus.auth.persistence.repository;

import com.smartcampus.auth.persistence.entity.UserPreferenceEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPreferenceJpaRepository extends JpaRepository<UserPreferenceEntity, UUID> {
}
