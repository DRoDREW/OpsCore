package com.opscore.eomp.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthenticationDtos {
    private AuthenticationDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 160) String fullName,
            @Email @NotBlank @Size(max = 320) String email,
            @NotBlank @Size(min = 12, max = 72) String password,
            @NotBlank @Size(max = 160) String organizationName) {
    }

    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {
    }

    public record PasswordResetRequest(@Email @NotBlank @Size(max = 320) String email) {
    }

    public record PasswordResetConfirmRequest(
            @NotBlank String token, @NotBlank @Size(min = 12, max = 72) String password) {
    }

    public record MessageResponse(String message) {
    }

    public record AuthenticationResponse(
            String accessToken, String tokenType, long expiresIn, UUID userId, String email) {
    }

    public record InvitationAcceptRequest(
            @NotBlank String token,
            @Size(max = 160) String fullName,
            @NotBlank @Size(min = 12, max = 72) String password) {
    }
}
