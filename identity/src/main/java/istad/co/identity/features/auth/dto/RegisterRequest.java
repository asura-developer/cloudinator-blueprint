package istad.co.identity.features.auth.dto;

import jakarta.validation.constraints.*;
import lombok.Builder;

@Builder
public record RegisterRequest(
        @NotEmpty(message = "Username is required")
        @Size(min = 5, max = 32, message = "Username must be between 5-32 characters")
        String username,

        @NotEmpty(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        @NotEmpty(message = "Password is required")
        @Size(min = 8, max = 32, message = "Password must be between 8-32 characters")
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).*$",
                message = "Password must contain uppercase, lowercase, and number")
        String password,

        @NotEmpty(message = "Password confirmation is required")
        String confirmedPassword,

        String firstName,
        String lastName,
        String timezone,

        @NotNull(message = "Terms acceptance is required")
        Boolean acceptTerms
) {}
