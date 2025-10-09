package istad.co.identity.features.auth.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record ChangePasswordRequest(
        @NotEmpty(message = "Old password is required")
        String oldPassword,

        @NotEmpty(message = "New password is required")
        @Size(min = 8, max = 32)
        String password,

        @NotEmpty(message = "Password confirmation is required")
        String confirmedPassword
) {}
