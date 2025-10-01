package istad.co.notificationservice.app.notification.dto;

import istad.co.notificationservice.domain.status.NotificationType;
import lombok.*;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendNotificationRequest {
    private Long userId;
    private NotificationType type;
    private String subject;
    private String body;
    private String recipientEmail;
    private String recipientPhone;
    private Map<String, String> metadata;
}