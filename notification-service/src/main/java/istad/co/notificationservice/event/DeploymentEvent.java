package istad.co.notificationservice.event;

import lombok.*;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentEvent {
    private String eventType;
    private Long deploymentId;
    private Long projectId;
    private Long userId;
    private String status;
    private String commitSha;
    private LocalDateTime timestamp;
    private Map<String, Object> metadata;
}
