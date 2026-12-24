package com.smartcampus.auth.persistence.repository;

import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.common.domain.UserRole;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleJpaRepository extends JpaRepository<RoleEntity, UUID> {

    Optional<RoleEntity> findByName(UserRole name);
}
