package com.smartcampus.security;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Validates permanent passwords without arbitrary composition rules.
 * Supports passphrases and password managers while respecting BCrypt's 72-byte limit
 * (rejecting oversized inputs rather than silently truncating).
 */
public final class PasswordPolicyValidator {

    private static final int MIN_LENGTH = 8;
    private static final int BCRYPT_MAX_BYTES = 72;
    private static final Set<String> COMMON_WEAK = Set.of(
            "password", "password123", "12345678", "123456789", "qwerty123", "admin123", "smartcampus"
    );

    private PasswordPolicyValidator() {
    }

    public static void validateOrThrow(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_LENGTH + " characters long");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new IllegalArgumentException("Password must not exceed 72 UTF-8 bytes");
        }
        if (COMMON_WEAK.contains(password.trim().toLowerCase())) {
            throw new IllegalArgumentException("Please choose a stronger, less common password");
        }
    }
}
