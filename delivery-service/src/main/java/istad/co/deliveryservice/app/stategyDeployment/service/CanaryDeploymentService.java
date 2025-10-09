package istad.co.deliveryservice.app.stategyDeployment.service;

import istad.co.deliveryservice.app.k8s.service.KubernetesService;
import istad.co.deliveryservice.app.stategyDeployment.dto.TrafficSplitDTO;
import istad.co.deliveryservice.app.stategyDeployment.repository.DeploymentStrategyRepository;
import istad.co.deliveryservice.app.stategyDeployment.repository.TrafficSplitRepository;
import istad.co.deliveryservice.domain.DeploymentAnalytics;
import istad.co.deliveryservice.domain.DeploymentStrategy;
import istad.co.deliveryservice.domain.TrafficSplit;
import istad.co.deliveryservice.domain.status.SplitType;
import istad.co.deliveryservice.domain.status.StrategyType;
import istad.co.deliveryservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CanaryDeploymentService {

    private final TrafficSplitRepository trafficSplitRepository;
    private final DeploymentStrategyRepository strategyRepository;
    private final KubernetesService kubernetesService;
    private final DeploymentAnalyticsService analyticsService;

    @Transactional
    public TrafficSplitDTO startCanaryDeployment(Long projectId, Long environmentId,
                                                 String dockerImage) throws Exception {
        log.info("Starting canary deployment for project: {}, environment: {}",
                projectId, environmentId);

        // Get deployment strategy
        DeploymentStrategy strategy = strategyRepository
                .findByProjectIdAndEnvironmentId(projectId, environmentId)
                .orElseThrow(() -> new IllegalStateException("No canary strategy configured"));

        if (strategy.getStrategyType() != StrategyType.CANARY) {
            throw new IllegalStateException("Project not configured for canary deployments");
        }

        // Deploy canary version
        String canaryDeploymentName = generateCanaryDeploymentName(projectId, environmentId);
        kubernetesService.deployToKubernetesWithName(
                projectId, environmentId, dockerImage, canaryDeploymentName);

        // Configure initial traffic split
        Integer initialPercentage = strategy.getCanaryPercentage();
        kubernetesService.configureTrafficSplit(
                projectId, environmentId,
                100 - initialPercentage, initialPercentage
        );

        // Create traffic split record
        TrafficSplit split = TrafficSplit.builder()
                .projectId(projectId)
                .environmentId(environmentId)
                .splitType(SplitType.CANARY)
                .currentPercentage(100 - initialPercentage)
                .targetPercentage(initialPercentage)
                .isActive(true)
                .nextIncrementAt(LocalDateTime.now()
                        .plusMinutes(strategy.getCanaryDurationMinutes()))
                .build();

        split = trafficSplitRepository.save(split);

        log.info("Canary deployment started with {}% traffic", initialPercentage);

        return mapToDTO(split);
    }

    @Scheduled(fixedDelay = 60000) // Check every minute
    @Transactional
    public void processCanaryIncrements() {
        LocalDateTime now = LocalDateTime.now();
        List<TrafficSplit> activeSplits = trafficSplitRepository
                .findByIsActiveAndSplitTypeAndNextIncrementAtBefore(
                        true, SplitType.CANARY, now);

        for (TrafficSplit split : activeSplits) {
            try {
                processCanaryIncrement(split);
            } catch (Exception e) {
                log.error("Failed to process canary increment: {}", split.getId(), e);
                handleCanaryFailure(split, e.getMessage());
            }
        }
    }

    private void processCanaryIncrement(TrafficSplit split) throws Exception {
        log.info("Processing canary increment for split: {}", split.getId());

        DeploymentStrategy strategy = strategyRepository
                .findByProjectIdAndEnvironmentId(split.getProjectId(), split.getEnvironmentId())
                .orElseThrow(() -> new IllegalStateException("Strategy not found"));

        // Check health metrics
        DeploymentAnalytics analytics = analyticsService.getLatestAnalytics(
                split.getTargetDeploymentId());

        if (!isCanaryHealthy(analytics, strategy)) {
            log.warn("Canary health check failed, rolling back");
            rollbackCanary(split.getId());
            return;
        }

        // Increment traffic
        Integer newPercentage = Math.min(
                split.getTargetPercentage() + strategy.getCanaryIncrement(),
                100
        );

        kubernetesService.configureTrafficSplit(
                split.getProjectId(), split.getEnvironmentId(),
                100 - newPercentage, newPercentage
        );

        split.setTargetPercentage(newPercentage);
        split.setCurrentPercentage(100 - newPercentage);

        if (newPercentage >= 100) {
            // Canary completed successfully
            split.setIsActive(false);
            split.setCompletedAt(LocalDateTime.now());
            log.info("Canary deployment completed successfully");
        } else {
            // Schedule next increment
            split.setNextIncrementAt(LocalDateTime.now()
                    .plusMinutes(strategy.getCanaryDurationMinutes()));
        }

        trafficSplitRepository.save(split);
    }

    @Transactional
    public void rollbackCanary(Long trafficSplitId) throws Exception {
        log.info("Rolling back canary deployment: {}", trafficSplitId);

        TrafficSplit split = trafficSplitRepository.findById(trafficSplitId)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic split not found"));

        // Restore 100% traffic to stable version
        kubernetesService.configureTrafficSplit(
                split.getProjectId(), split.getEnvironmentId(),
                100, 0
        );

        // Delete canary deployment
        String canaryName = generateCanaryDeploymentName(
                split.getProjectId(), split.getEnvironmentId());
        kubernetesService.deleteDeploymentByName(
                split.getProjectId(), split.getEnvironmentId(), canaryName);

        split.setIsActive(false);
        split.setCompletedAt(LocalDateTime.now());
        trafficSplitRepository.save(split);

        log.info("Canary rolled back successfully");
    }

    private boolean isCanaryHealthy(DeploymentAnalytics analytics,
                                    DeploymentStrategy strategy) {
        if (analytics == null) {
            return false;
        }

        // Check error rate
        if (analytics.getErrorRatePercent() != null &&
                analytics.getErrorRatePercent() > strategy.getErrorRateThreshold()) {
            log.warn("Error rate too high: {}%", analytics.getErrorRatePercent());
            return false;
        }

        // Check response time
        if (analytics.getAvgResponseTimeMs() != null &&
                analytics.getAvgResponseTimeMs() > strategy.getResponseTimeThresholdMs()) {
            log.warn("Response time too high: {}ms", analytics.getAvgResponseTimeMs());
            return false;
        }

        // Check restart count
        if (analytics.getRestartCount() != null && analytics.getRestartCount() > 0) {
            log.warn("Pod restarts detected: {}", analytics.getRestartCount());
            return false;
        }

        return true;
    }

    private void handleCanaryFailure(TrafficSplit split, String reason) {
        try {
            DeploymentStrategy strategy = strategyRepository
                    .findByProjectIdAndEnvironmentId(split.getProjectId(), split.getEnvironmentId())
                    .orElse(null);

            if (strategy != null && strategy.getAutoRollback()) {
                log.info("Auto-rollback enabled, rolling back canary");
                rollbackCanary(split.getId());
            }
        } catch (Exception e) {
            log.error("Failed to auto-rollback canary", e);
        }
    }

    private String generateCanaryDeploymentName(Long projectId, Long environmentId) {
        return String.format("project-%d-env-%d-canary", projectId, environmentId);
    }

    private TrafficSplitDTO mapToDTO(TrafficSplit split) {
        return TrafficSplitDTO.builder()
                .id(split.getId())
                .projectId(split.getProjectId())
                .environmentId(split.getEnvironmentId())
                .currentDeploymentId(split.getCurrentDeploymentId())
                .targetDeploymentId(split.getTargetDeploymentId())
                .splitType(split.getSplitType())
                .currentPercentage(split.getCurrentPercentage())
                .targetPercentage(split.getTargetPercentage())
                .isActive(split.getIsActive())
                .startedAt(split.getStartedAt())
                .completedAt(split.getCompletedAt())
                .nextIncrementAt(split.getNextIncrementAt())
                .build();
    }

    @Transactional
    public TrafficSplitDTO manualIncrement(Long trafficSplitId) throws Exception {
        log.info("Manual canary increment: {}", trafficSplitId);

        TrafficSplit split = trafficSplitRepository.findById(trafficSplitId)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic split not found"));

        DeploymentStrategy strategy = strategyRepository
                .findByProjectIdAndEnvironmentId(split.getProjectId(), split.getEnvironmentId())
                .orElseThrow(() -> new IllegalStateException("Strategy not found"));

        // Check health before incrementing
        DeploymentAnalytics analytics = analyticsService.getLatestAnalytics(
                split.getTargetDeploymentId());

        if (!isCanaryHealthy(analytics, strategy)) {
            throw new IllegalStateException("Canary health check failed. Cannot increment traffic.");
        }

        // Increment traffic
        Integer newPercentage = Math.min(
                split.getTargetPercentage() + strategy.getCanaryIncrement(),
                100
        );

        kubernetesService.configureTrafficSplit(
                split.getProjectId(), split.getEnvironmentId(),
                100 - newPercentage, newPercentage
        );

        split.setTargetPercentage(newPercentage);
        split.setCurrentPercentage(100 - newPercentage);

        if (newPercentage >= 100) {
            split.setIsActive(false);
            split.setCompletedAt(LocalDateTime.now());
        } else {
            split.setNextIncrementAt(LocalDateTime.now()
                    .plusMinutes(strategy.getCanaryDurationMinutes()));
        }

        split = trafficSplitRepository.save(split);

        return mapToDTO(split);
    }

    @Transactional
    public TrafficSplitDTO promoteCanary(Long trafficSplitId) throws Exception {
        log.info("Promoting canary to 100%: {}", trafficSplitId);

        TrafficSplit split = trafficSplitRepository.findById(trafficSplitId)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic split not found"));

        // Switch to 100% canary
        kubernetesService.configureTrafficSplit(
                split.getProjectId(), split.getEnvironmentId(),
                0, 100
        );

        split.setTargetPercentage(100);
        split.setCurrentPercentage(0);
        split.setIsActive(false);
        split.setCompletedAt(LocalDateTime.now());

        split = trafficSplitRepository.save(split);

        // Delete old stable deployment
        String stableDeploymentName = generateDeploymentName(
                split.getProjectId(), split.getEnvironmentId());
        kubernetesService.deleteDeploymentByName(
                split.getProjectId(), split.getEnvironmentId(), stableDeploymentName);

        return mapToDTO(split);
    }

    @Transactional(readOnly = true)
    public TrafficSplitDTO getCanaryStatus(Long trafficSplitId) {
        TrafficSplit split = trafficSplitRepository.findById(trafficSplitId)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic split not found"));
        return mapToDTO(split);
    }

    private String generateDeploymentName(Long projectId, Long environmentId) {
        return String.format("project-%d-env-%d", projectId, environmentId);
    }

}
