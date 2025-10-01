package istad.co.subscriptionservice.app.event;

import lombok.*;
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
    private Long planId;
    private String status;
    private Map<String, Object> metadata;
    private LocalDateTime timestamp;
}
