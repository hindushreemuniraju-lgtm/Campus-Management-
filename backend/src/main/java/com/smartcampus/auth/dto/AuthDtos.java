package com.smartcampus.auth.dto;

import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.common.domain.UserRole;
import jakarta.validation.constraints.NotBlank;
import java.util.Set;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Login identifier is required") String identifier,
            @NotBlank(message = "Password is required") String password
    ) {}

    public record ActivateAccountRequest(
            @NotBlank(message = "Login identifier is required") String identifier,
            @NotBlank(message = "Activation token is required") String token,
            @NotBlank(message = "New password is required") String newPassword
    ) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required") String currentPassword,
            @NotBlank(message = "New password is required") String newPassword
    ) {}

    public record ForgotPasswordRequest(
            @NotBlank(message = "Login identifier is required") String identifier
    ) {}

    public record ResetPasswordRequest(
            @NotBlank(message = "Reset token is required") String token,
            @NotBlank(message = "New password is required") String newPassword
    ) {}

    public record UserSessionResponse(
            UUID userId,
            String loginIdentifier,
            Set<UserRole> roles,
            AccountStatus accountStatus,
            boolean mustChangePassword,
            UUID studentId,
            UUID teacherId,
            String preferredPalette,
            String preferredTheme
    ) {}

    public record MessageResponse(String message) {}
}
