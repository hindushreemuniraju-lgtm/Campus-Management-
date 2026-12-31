package com.smartcampus.auth.persistence.repository;

import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.UserEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserJpaRepository extends JpaRepository<UserEntity, UUID> {

    Optional<UserEntity> findByLoginIdentifier(String loginIdentifier);

    boolean existsByLoginIdentifier(String loginIdentifier);

    long countByAccountStatus(AccountStatus status);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserEntity u SET u.lastLoginAt = :now WHERE u.id = :id")
    int updateLastLoginAt(@Param("id") UUID id, @Param("now") Instant now);

    List<UserEntity> findByStudentIdIn(Collection<UUID> studentIds);

    List<UserEntity> findByTeacherIdIn(Collection<UUID> teacherIds);

    @Query("""
            SELECT u FROM UserEntity u
            WHERE u.studentId IS NOT NULL
              AND (:status IS NULL OR u.accountStatus = :status)
              AND (:search IS NULL OR UPPER(u.loginIdentifier) LIKE CONCAT('%', UPPER(:search), '%'))
            """)
    Page<UserEntity> searchStudentAccounts(
            @Param("status") AccountStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
            SELECT u FROM UserEntity u
            WHERE u.teacherId IS NOT NULL
              AND (:status IS NULL OR u.accountStatus = :status)
              AND (:search IS NULL OR UPPER(u.loginIdentifier) LIKE CONCAT('%', UPPER(:search), '%'))
            """)
    Page<UserEntity> searchTeacherAccounts(
            @Param("status") AccountStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
            SELECT DISTINCT u FROM UserEntity u
            JOIN u.roles r
            WHERE r.name IN (com.smartcampus.common.domain.UserRole.ADMIN, com.smartcampus.common.domain.UserRole.PRIMARY_ADMIN)
            ORDER BY u.createdAt ASC, u.loginIdentifier ASC
            """)
    List<UserEntity> findAdminAccounts();

    @Query("""
            SELECT COUNT(DISTINCT u) FROM UserEntity u
            JOIN u.roles r
            WHERE r.name IN (com.smartcampus.common.domain.UserRole.ADMIN, com.smartcampus.common.domain.UserRole.PRIMARY_ADMIN)
            """)
    long countDistinctAdminAccounts();

    @Query("""
            SELECT COUNT(DISTINCT u) FROM UserEntity u
            JOIN u.roles r
            WHERE r.name = com.smartcampus.common.domain.UserRole.PRIMARY_ADMIN
              AND u.accountStatus = com.smartcampus.auth.domain.AccountStatus.ACTIVE
            """)
    long countActivePrimaryAdmins();
}
