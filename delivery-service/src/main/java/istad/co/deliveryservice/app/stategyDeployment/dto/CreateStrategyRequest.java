package istad.co.deliveryservice.app.stategyDeployment.dto;

import istad.co.deliveryservice.domain.status.StrategyType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateStrategyRequest {
    @NotNull
    private Long projectId;

    @NotNull
    private Long environmentId;

    @NotNull
    private StrategyType strategyType;

    private Boolean isDefault = false;

    // Blue-Green
    private String blueGreenSwitchMode;

    // Canary
    private Integer canaryPercentage = 10;
    private Integer canaryIncrement = 10;
    private Integer canaryDurationMinutes = 10;
    private Boolean autoPromote = false;
    private Boolean autoRollback = true;

    // Health checks
    private String healthCheckPath = "/actuator/health";
    private Integer successThreshold = 3;
    private Integer failureThreshold = 2;
    private Double errorRateThreshold = 5.0;
    private Integer responseTimeThresholdMs = 1000;
}
