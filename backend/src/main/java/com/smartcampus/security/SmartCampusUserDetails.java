package com.smartcampus.security;

import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.common.domain.UserRole;
import java.time.Instant;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Spring Security {@link UserDetails} adapter backed by {@link UserEntity}.
 */
public class SmartCampusUserDetails implements UserDetails {

    private final UUID userId;
    private final String loginIdentifier;
    private final String passwordHash;
    private final AccountStatus accountStatus;
    private final boolean mustChangePassword;
    private final UUID studentId;
    private final UUID teacherId;
    private final Instant passwordChangedAt;
    private final Set<UserRole> roles;
    private final Set<GrantedAuthority> authorities;

    public SmartCampusUserDetails(UserEntity user) {
        this.userId = user.getId();
        this.loginIdentifier = user.getLoginIdentifier();
        this.passwordHash = user.getPasswordHash();
        this.accountStatus = user.getAccountStatus();
        this.mustChangePassword = user.isMustChangePassword();
        this.studentId = user.getStudentId();
        this.teacherId = user.getTeacherId();
        this.passwordChangedAt = user.getPasswordChangedAt();
        this.roles = user.getRoles().stream()
                .map(r -> r.getName())
                .collect(Collectors.toUnmodifiableSet());
        this.authorities = this.roles.stream()
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r.name()))
                .collect(Collectors.toUnmodifiableSet());
    }

    public UUID getUserId() {
        return userId;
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

    public Instant getPasswordChangedAt() {
        return passwordChangedAt;
    }

    public Set<UserRole> getRoles() {
        return roles;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return loginIdentifier;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountStatus != AccountStatus.TEMPORARILY_LOCKED;
    }

    @Override
    public boolean isEnabled() {
        return accountStatus == AccountStatus.ACTIVE;
    }
}
