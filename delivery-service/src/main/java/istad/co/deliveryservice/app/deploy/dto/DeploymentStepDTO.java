package istad.co.deliveryservice.app.deploy.dto;

import istad.co.deliveryservice.domain.status.StepStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentStepDTO {
    private Long id;
    private String stepName;
    private Integer stepOrder;
    private StepStatus status;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Long durationSeconds;
    private String errorMessage;
}

