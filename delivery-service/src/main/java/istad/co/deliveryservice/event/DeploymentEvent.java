package istad.co.deliveryservice.event;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentEvent {
    private String eventType;
    private Long deploymentId;
    private Long projectId;
    private Long environmentId;
    private Long userId;
    private String status;
    private String commitSha;
    private LocalDateTime timestamp;
}
