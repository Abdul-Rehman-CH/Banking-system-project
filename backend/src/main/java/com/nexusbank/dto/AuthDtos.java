package com.nexusbank.dto;

import com.nexusbank.domain.enums.RoleName;
import com.nexusbank.domain.enums.UserStatus;
import jakarta.validation.constraints.*;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(min = 6, max = 100) String password
    ) {}

    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank
            @Pattern(
                    regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&#^()_+=-]).{8,100}$",
                    message = "Password must be 8+ chars with uppercase, lowercase, digit, and special symbol"
            )
            String password
    ) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank
            @Pattern(
                    regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&#^()_+=-]).{8,100}$",
                    message = "Password must be 8+ chars with uppercase, lowercase, digit, and special symbol"
            )
            String newPassword
    ) {}

    public record UserProfileDto(
            UUID userId,
            String fullName,
            String email,
            RoleName role,
            UserStatus status,
            boolean twoFactorEnabled
    ) {}

    public record AuthResponse(
            String token,
            String tokenType,
            long expiresInMs,
            UserProfileDto user
    ) {}
}