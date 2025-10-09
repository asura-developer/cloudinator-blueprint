package istad.co.deliveryservice.app.stategyDeployment.service;

import istad.co.deliveryservice.app.deploy.repository.DeploymentRepository;
import istad.co.deliveryservice.app.k8s.service.KubernetesService;
import istad.co.deliveryservice.app.stategyDeployment.dto.DeploymentComparisonDTO;
import istad.co.deliveryservice.app.stategyDeployment.dto.ProjectAnalyticsSummaryDTO;
import istad.co.deliveryservice.app.stategyDeployment.repository.DeploymentAnalyticsRepository;
import istad.co.deliveryservice.domain.Deployment;
import istad.co.deliveryservice.domain.DeploymentAnalytics;
import istad.co.deliveryservice.domain.status.DeploymentStatus;
import istad.co.deliveryservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeploymentAnalyticsService {

    private final DeploymentAnalyticsRepository analyticsRepository;
    private final DeploymentRepository deploymentRepository;
    private final KubernetesService kubernetesService;

    @Transactional
    public DeploymentAnalytics captureDeploymentMetrics(Long deploymentId) {
        log.info("Capturing metrics for deployment: {}", deploymentId);

        Deployment deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment not found"));

        DeploymentAnalytics analytics = DeploymentAnalytics.builder()
                .deploymentId(deploymentId)
                .projectId(deployment.getProjectId())
                .build();

        // Calculate build duration
        if (deployment.getBuildStartTime() != null && deployment.getBuildEndTime() != null) {
            analytics.setBuildDurationSeconds(
                    Duration.between(deployment.getBuildStartTime(),
                            deployment.getBuildEndTime()).getSeconds()
            );
        }

        // Calculate deployment duration
        if (deployment.getDeployStartTime() != null && deployment.getDeployEndTime() != null) {
            analytics.setDeployDurationSeconds(
                    Duration.between(deployment.getDeployStartTime(),
                            deployment.getDeployEndTime()).getSeconds()
            );
        }

        // Calculate total duration
        if (deployment.getBuildStartTime() != null && deployment.getDeployEndTime() != null) {
            analytics.setTotalDurationSeconds(
                    Duration.between(deployment.getBuildStartTime(),
                            deployment.getDeployEndTime()).getSeconds()
            );
        }

        // Get Kubernetes metrics
        try {
            Map<String, Object> k8sMetrics = kubernetesService.getDeploymentMetrics(
                    deployment.getProjectId(), deployment.getEnvironmentId());

            if (k8sMetrics != null) {
                analytics.setCpuUsagePercent((Double) k8sMetrics.get("cpuUsagePercent"));
                analytics.setMemoryUsageMb(((Number) k8sMetrics.get("memoryUsageMb")).longValue());
                analytics.setRestartCount((Integer) k8sMetrics.get("restartCount"));
            }
        } catch (Exception e) {
            log.warn("Failed to fetch Kubernetes metrics: {}", e.getMessage());
        }

        // Calculate estimated cost (simplified)
        BigDecimal estimatedCost = calculateEstimatedCost(analytics);
        analytics.setEstimatedCostUsd(estimatedCost);

        return analyticsRepository.save(analytics);
    }

    @Transactional
    public void updatePerformanceMetrics(Long deploymentId,
                                         Integer avgResponseTime,
                                         Double errorRate,
                                         Double successRate) {
        DeploymentAnalytics analytics = analyticsRepository
                .findByDeploymentId(deploymentId)
                .orElseGet(() -> {
                    DeploymentAnalytics newAnalytics = DeploymentAnalytics.builder()
                            .deploymentId(deploymentId)
                            .build();
                    return analyticsRepository.save(newAnalytics);
                });

        analytics.setAvgResponseTimeMs(avgResponseTime);
        analytics.setErrorRatePercent(errorRate);
        analytics.setSuccessRatePercent(successRate);

        analyticsRepository.save(analytics);
    }

    @Transactional(readOnly = true)
    public DeploymentAnalytics getLatestAnalytics(Long deploymentId) {
        return analyticsRepository.findByDeploymentId(deploymentId).orElse(null);
    }

    @Transactional(readOnly = true)
    public ProjectAnalyticsSummaryDTO getProjectAnalytics(Long projectId,
                                                          LocalDateTime startDate,
                                                          LocalDateTime endDate) {
        List<Deployment> deployments = deploymentRepository
                .findByProjectIdAndCreatedAtBetween(projectId, startDate, endDate);

        List<DeploymentAnalytics> analyticsList = analyticsRepository
                .findByProjectIdAndTimestampBetween(projectId, startDate, endDate);

        return ProjectAnalyticsSummaryDTO.builder()
                .projectId(projectId)
                .totalDeployments((long) deployments.size())
                .successfulDeployments(countSuccessfulDeployments(deployments))
                .failedDeployments(countFailedDeployments(deployments))
                .averageBuildTime(calculateAverageBuildTime(analyticsList))
                .averageDeployTime(calculateAverageDeployTime(analyticsList))
                .totalCost(calculateTotalCost(analyticsList))
                .averageResponseTime(calculateAverageResponseTime(analyticsList))
                .averageErrorRate(calculateAverageErrorRate(analyticsList))
                .period(String.format("%s to %s", startDate, endDate))
                .build();
    }

    @Transactional(readOnly = true)
    public List<DeploymentComparisonDTO> compareDeployments(Long deploymentId1,
                                                            Long deploymentId2) {
        DeploymentAnalytics analytics1 = analyticsRepository
                .findByDeploymentId(deploymentId1)
                .orElseThrow(() -> new ResourceNotFoundException("Analytics not found"));

        DeploymentAnalytics analytics2 = analyticsRepository
                .findByDeploymentId(deploymentId2)
                .orElseThrow(() -> new ResourceNotFoundException("Analytics not found"));

        List<DeploymentComparisonDTO> comparisons = new ArrayList<>();

        // Compare build time
        comparisons.add(DeploymentComparisonDTO.builder()
                .metric("Build Duration")
                .deployment1Value(analytics1.getBuildDurationSeconds())
                .deployment2Value(analytics2.getBuildDurationSeconds())
                .unit("seconds")
                .build());

        // Compare response time
        comparisons.add(DeploymentComparisonDTO.builder()
                .metric("Avg Response Time")
                .deployment1Value(analytics1.getAvgResponseTimeMs())
                .deployment2Value(analytics2.getAvgResponseTimeMs())
                .unit("ms")
                .build());

        // Compare error rate
        comparisons.add(DeploymentComparisonDTO.builder()
                .metric("Error Rate")
                .deployment1Value(analytics1.getErrorRatePercent())
                .deployment2Value(analytics2.getErrorRatePercent())
                .unit("%")
                .build());

        return comparisons;
    }

    private BigDecimal calculateEstimatedCost(DeploymentAnalytics analytics) {
        // Simplified cost calculation
        BigDecimal baseCost = new BigDecimal("0.01"); // $0.01 per deployment

        if (analytics.getBuildDurationSeconds() != null) {
            BigDecimal buildCost = new BigDecimal(analytics.getBuildDurationSeconds())
                    .divide(new BigDecimal("3600"), 4, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("0.10")); // $0.10 per hour
            baseCost = baseCost.add(buildCost);
        }

        return baseCost;
    }

    private long countSuccessfulDeployments(List<Deployment> deployments) {
        return deployments.stream()
                .filter(d -> d.getStatus() == DeploymentStatus.READY)
                .count();
    }

    private long countFailedDeployments(List<Deployment> deployments) {
        return deployments.stream()
                .filter(d -> d.getStatus() == DeploymentStatus.ERROR)
                .count();
    }

    private Double calculateAverageBuildTime(List<DeploymentAnalytics> analyticsList) {
        return analyticsList.stream()
                .filter(a -> a.getBuildDurationSeconds() != null)
                .mapToLong(DeploymentAnalytics::getBuildDurationSeconds)
                .average()
                .orElse(0.0);
    }

    private Double calculateAverageDeployTime(List<DeploymentAnalytics> analyticsList) {
        return analyticsList.stream()
                .filter(a -> a.getDeployDurationSeconds() != null)
                .mapToLong(DeploymentAnalytics::getDeployDurationSeconds)
                .average()
                .orElse(0.0);
    }

    private BigDecimal calculateTotalCost(List<DeploymentAnalytics> analyticsList) {
        return analyticsList.stream()
                .filter(a -> a.getEstimatedCostUsd() != null)
                .map(DeploymentAnalytics::getEstimatedCostUsd)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Double calculateAverageResponseTime(List<DeploymentAnalytics> analyticsList) {
        return analyticsList.stream()
                .filter(a -> a.getAvgResponseTimeMs() != null)
                .mapToInt(DeploymentAnalytics::getAvgResponseTimeMs)
                .average()
                .orElse(0.0);
    }

    private Double calculateAverageErrorRate(List<DeploymentAnalytics> analyticsList) {
        return analyticsList.stream()
                .filter(a -> a.getErrorRatePercent() != null)
                .mapToDouble(DeploymentAnalytics::getErrorRatePercent)
                .average()
                .orElse(0.0);
    }
}

