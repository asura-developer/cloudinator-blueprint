package istad.co.identity.features.client.dto;

import istad.co.identity.domain.NotificationType;
import lombok.Builder;

import java.util.Map;

@Builder
public record NotificationRequest(
        Long userId,
        String email,
        NotificationType type,
        String template,
        Map<String, Object> data
) {}
