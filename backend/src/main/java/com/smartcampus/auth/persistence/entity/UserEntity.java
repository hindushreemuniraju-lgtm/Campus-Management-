package com.smartcampus.auth.persistence.entity;

import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Authentication user account entity, separated from academic Student/Teacher records.
 * Never exposes passwordHash in toString().
 */
@Entity
@Table(name = "users")
public class UserEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "login_identifier", nullable = false, unique = true, length = 60)
    private String loginIdentifier;

    @Column(name = "password_hash", nullable = false, length = 120)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 30)
    private AccountStatus accountStatus;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "student_id", unique = true)
    private UUID studentId;

    @Column(name = "teacher_id", unique = true)
    private UUID teacherId;

    @Column(name = "email", length = 160)
    private String email;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "password_changed_at")
    private Instant passwordChangedAt;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<RoleEntity> roles = new HashSet<>();

    protected UserEntity() {
    }

    public UserEntity(
            UUID id,
            String loginIdentifier,
            String passwordHash,
            AccountStatus accountStatus,
            boolean mustChangePassword,
            UUID studentId,
            UUID teacherId,
            Set<RoleEntity> roles
    ) {
        this.id = id;
        this.loginIdentifier = loginIdentifier.trim().toUpperCase();
        this.passwordHash = passwordHash;
        this.accountStatus = accountStatus;
        this.mustChangePassword = mustChangePassword;
        this.studentId = studentId;
        this.teacherId = teacherId;
        this.roles = new HashSet<>(roles);
    }

    public UUID getId() {
        return id;
    }

    public String getLoginIdentifier() {
        return loginIdentifier;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public UUID getTeacherId() {
        return teacherId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = (email == null || email.isBlank()) ? null : email.trim().toLowerCase();
    }

    public boolean hasRole(com.smartcampus.common.domain.UserRole role) {
        return roles.stream().anyMatch(r -> r.getName() == role);
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public Instant getPasswordChangedAt() {
        return passwordChangedAt;
    }

    public Set<RoleEntity> getRoles() {
        return Set.copyOf(roles);
    }

    public void activateWithPassword(String newPasswordHash, Instant now) {
        this.passwordHash = newPasswordHash;
        this.accountStatus = AccountStatus.ACTIVE;
        this.mustChangePassword = false;
        this.passwordChangedAt = now;
    }

    public void updatePassword(String newPasswordHash, Instant now) {
        this.passwordHash = newPasswordHash;
        this.mustChangePassword = false;
        this.passwordChangedAt = now;
    }

    public void recordLogin(Instant now) {
        this.lastLoginAt = now;
    }

    public void setAccountStatus(AccountStatus accountStatus) {
        this.accountStatus = accountStatus;
    }

    @Override
    public String toString() {
        return "UserEntity{id=" + id + ", loginIdentifier='" + loginIdentifier + "', status=" + accountStatus + "}";
    }
}
