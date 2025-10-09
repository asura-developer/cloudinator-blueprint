package istad.co.deliveryservice.app.stategyDeployment.dto;

import istad.co.deliveryservice.domain.status.StrategyType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentStrategyDTO {
    private Long id;
    private Long projectId;
    private Long environmentId;
    private StrategyType strategyType;
    private Boolean isDefault;
    private String blueGreenSwitchMode;
    private Integer canaryPercentage;
    private Integer canaryIncrement;
    private Integer canaryDurationMinutes;
    private Boolean autoPromote;
    private Boolean autoRollback;
    private String healthCheckPath;
    private Integer successThreshold;
    private Integer failureThreshold;
    private Double errorRateThreshold;
    private Integer responseTimeThresholdMs;
    private LocalDateTime createdAt;
}
