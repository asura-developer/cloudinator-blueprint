package istad.co.deliveryservice.app.stategyDeployment.dto;

import istad.co.deliveryservice.domain.status.SplitType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrafficSplitDTO {
    private Long id;
    private Long projectId;
    private Long environmentId;
    private Long currentDeploymentId;
    private Long targetDeploymentId;
    private SplitType splitType;
    private Integer currentPercentage;
    private Integer targetPercentage;
    private Boolean isActive;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime nextIncrementAt;
}

