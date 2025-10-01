package istad.co.notificationservice.app.notification.dto;

import istad.co.notificationservice.domain.status.NotificationStatus;
import istad.co.notificationservice.domain.status.NotificationType;
import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDTO {
    private Long id;
    private Long userId;
    private NotificationType type;
    private String subject;
    private String body;
    private String recipientEmail;
    private NotificationStatus status;
    private LocalDateTime sentAt;
    private LocalDateTime createdAt;
}
