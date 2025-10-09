package istad.co.deliveryservice.app.stategyDeployment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentAnalyticsDTO {
    private Long id;
    private Long deploymentId;
    private Long projectId;
    private Long buildDurationSeconds;
    private Boolean buildCacheHit;
    private Long dockerImageSizeMb;
    private Long deployDurationSeconds;
    private Long totalDurationSeconds;
    private Double cpuUsagePercent;
    private Long memoryUsageMb;
    private Integer avgResponseTimeMs;
    private Double errorRatePercent;
    private Double successRatePercent;
    private Integer healthCheckFailures;
    private Integer restartCount;
    private BigDecimal estimatedCostUsd;
    private LocalDateTime timestamp;
}