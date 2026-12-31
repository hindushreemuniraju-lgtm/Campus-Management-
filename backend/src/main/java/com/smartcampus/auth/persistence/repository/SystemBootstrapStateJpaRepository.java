package com.smartcampus.auth.persistence.repository;

import com.smartcampus.auth.persistence.entity.SystemBootstrapStateEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemBootstrapStateJpaRepository extends JpaRepository<SystemBootstrapStateEntity, String> {
}
