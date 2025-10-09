package istad.co.identity.features.user.dto;

import istad.co.identity.domain.User;
import istad.co.identity.domain.status.UserStatus;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record UserResponse(
        Long id,
        String uuid,
        String username,
        String email,
        String firstName,
        String lastName,
        String profileImage,
        String phoneNumber,
        String timezone,
        UserStatus status,
        Boolean emailVerified,
        LocalDateTime lastLoginAt,
        List<String> authorities
) {}
