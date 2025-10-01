package istad.co.deliveryservice.app.deploy.dto;

import istad.co.deliveryservice.domain.status.DeploymentStatus;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentDTO {
    private Long id;
    private String deploymentNumber;
    private Long projectId;
    private Long environmentId;
    private Long userId;
    private DeploymentStatus status;
    private String commitSha;
    private String commitMessage;
    private String branch;
    private String authorName;
    private String authorEmail;
    private LocalDateTime buildStartTime;
    private LocalDateTime buildEndTime;
    private LocalDateTime deployStartTime;
    private LocalDateTime deployEndTime;
    private Long totalDurationSeconds;
    private String url;
    private String dockerImage;
    private String errorMessage;
    private Boolean isProductionDeployment;
    private Boolean isRollback;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<DeploymentStepDTO> steps;
}
