package istad.co.deliveryservice.app.stategyDeployment.controller;

import istad.co.deliveryservice.app.stategyDeployment.dto.DeploymentAnalyticsDTO;
import istad.co.deliveryservice.app.stategyDeployment.dto.DeploymentComparisonDTO;
import istad.co.deliveryservice.app.stategyDeployment.dto.ProjectAnalyticsSummaryDTO;
import istad.co.deliveryservice.app.stategyDeployment.service.DeploymentAnalyticsService;
import istad.co.deliveryservice.domain.DeploymentAnalytics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/deployment-analytics")
@RequiredArgsConstructor
@Slf4j
public class DeploymentAnalyticsController {

    private final DeploymentAnalyticsService analyticsService;

    @GetMapping("/deployment/{deploymentId}")
    public ResponseEntity<DeploymentAnalyticsDTO> getDeploymentAnalytics(
            @PathVariable Long deploymentId) {
        DeploymentAnalytics analytics = analyticsService.getLatestAnalytics(deploymentId);
        if (analytics == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(mapToDTO(analytics));
    }

    @GetMapping("/project/{projectId}/summary")
    public ResponseEntity<ProjectAnalyticsSummaryDTO> getProjectAnalytics(
            @PathVariable Long projectId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        ProjectAnalyticsSummaryDTO summary = analyticsService.getProjectAnalytics(
                projectId, startDate, endDate);
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/compare")
    public ResponseEntity<List<DeploymentComparisonDTO>> compareDeployments(
            @RequestParam Long deployment1Id,
            @RequestParam Long deployment2Id) {
        List<DeploymentComparisonDTO> comparison = analyticsService.compareDeployments(
                deployment1Id, deployment2Id);
        return ResponseEntity.ok(comparison);
    }

    @PostMapping("/deployment/{deploymentId}/capture")
    public ResponseEntity<DeploymentAnalyticsDTO> captureMetrics(
            @PathVariable Long deploymentId) {
        DeploymentAnalytics analytics = analyticsService.captureDeploymentMetrics(deploymentId);
        return ResponseEntity.ok(mapToDTO(analytics));
    }

    @PutMapping("/deployment/{deploymentId}/performance")
    public ResponseEntity<Void> updatePerformanceMetrics(
            @PathVariable Long deploymentId,
            @RequestParam Integer avgResponseTime,
            @RequestParam Double errorRate,
            @RequestParam Double successRate) {
        analyticsService.updatePerformanceMetrics(
                deploymentId, avgResponseTime, errorRate, successRate);
        return ResponseEntity.ok().build();
    }

    private DeploymentAnalyticsDTO mapToDTO(DeploymentAnalytics analytics) {
        return DeploymentAnalyticsDTO.builder()
                .id(analytics.getId())
                .deploymentId(analytics.getDeploymentId())
                .projectId(analytics.getProjectId())
                .buildDurationSeconds(analytics.getBuildDurationSeconds())
                .buildCacheHit(analytics.getBuildCacheHit())
                .dockerImageSizeMb(analytics.getDockerImageSizeMb())
                .deployDurationSeconds(analytics.getDeployDurationSeconds())
                .totalDurationSeconds(analytics.getTotalDurationSeconds())
                .cpuUsagePercent(analytics.getCpuUsagePercent())
                .memoryUsageMb(analytics.getMemoryUsageMb())
                .avgResponseTimeMs(analytics.getAvgResponseTimeMs())
                .errorRatePercent(analytics.getErrorRatePercent())
                .successRatePercent(analytics.getSuccessRatePercent())
                .healthCheckFailures(analytics.getHealthCheckFailures())
                .restartCount(analytics.getRestartCount())
                .estimatedCostUsd(analytics.getEstimatedCostUsd())
                .timestamp(analytics.getTimestamp())
                .build();
    }
}
