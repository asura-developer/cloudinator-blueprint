package istad.co.deliveryservice.app.stategyDeployment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectAnalyticsSummaryDTO {
    private Long projectId;
    private Long totalDeployments;
    private Long successfulDeployments;
    private Long failedDeployments;
    private Double successRate;
    private Double averageBuildTime;
    private Double averageDeployTime;
    private BigDecimal totalCost;
    private Double averageResponseTime;
    private Double averageErrorRate;
    private String period;
}
