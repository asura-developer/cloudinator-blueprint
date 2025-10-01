package istad.co.notificationservice.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionEvent {
    private String eventType;
    private Long subscriptionId;
    private Long userId;
    private String status;
    private LocalDateTime timestamp;
    private Map<String, Object> metadata;
}
