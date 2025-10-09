package istad.co.deliveryservice.app.stategyDeployment.service;

import istad.co.deliveryservice.app.deploy.repository.DeploymentRepository;
import istad.co.deliveryservice.app.k8s.service.KubernetesService;
import istad.co.deliveryservice.app.stategyDeployment.dto.TrafficSplitDTO;
import istad.co.deliveryservice.app.stategyDeployment.repository.TrafficSplitRepository;
import istad.co.deliveryservice.domain.Deployment;
import istad.co.deliveryservice.domain.TrafficSplit;
import istad.co.deliveryservice.domain.status.DeploymentStatus;
import istad.co.deliveryservice.domain.status.SplitType;
import istad.co.deliveryservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class BlueGreenDeploymentService {

    private final TrafficSplitRepository trafficSplitRepository;
    private final DeploymentRepository deploymentRepository;
    private final KubernetesService kubernetesService;
    private final DeploymentAnalyticsService analyticsService;

    @Transactional
    public TrafficSplitDTO startBlueGreenDeployment(Long projectId, Long environmentId,
                                                    String dockerImage) throws Exception {
        log.info("Starting blue-green deployment for project: {}, environment: {}",
                projectId, environmentId);

        // Get current active deployment (Blue)
        Optional<Deployment> currentDeploymentOpt = deploymentRepository
                .findFirstByProjectIdAndEnvironmentIdAndStatusOrderByCreatedAtDesc(
                        projectId, environmentId, DeploymentStatus.READY);

        if (currentDeploymentOpt.isEmpty()) {
            throw new IllegalStateException("No active deployment found for blue-green switch");
        }

        Deployment blueDeployment = currentDeploymentOpt.get();

        // Deploy new version (Green)
        String greenDeploymentName = generateGreenDeploymentName(projectId, environmentId);
        kubernetesService.deployToKubernetesWithName(
                projectId, environmentId, dockerImage, greenDeploymentName);

        // Wait for green deployment to be ready
        kubernetesService.verifyDeployment(projectId, environmentId);

        // Create traffic split record
        TrafficSplit split = TrafficSplit.builder()
                .projectId(projectId)
                .environmentId(environmentId)
                .currentDeploymentId(blueDeployment.getId())
                .splitType(SplitType.BLUE_GREEN)
                .currentPercentage(100)
                .targetPercentage(0)
                .isActive(true)
                .build();

        split = trafficSplitRepository.save(split);

        log.info("Blue-green deployment prepared. Green environment ready for testing.");

        return mapTrafficSplitToDTO(split);
    }

    @Transactional
    public TrafficSplitDTO promoteGreenToBlue(Long trafficSplitId) throws Exception {
        log.info("Promoting green deployment to blue: {}", trafficSplitId);

        TrafficSplit split = trafficSplitRepository.findById(trafficSplitId)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic split not found"));

        // Switch traffic to green (100%)
        kubernetesService.switchTrafficToGreen(
                split.getProjectId(), split.getEnvironmentId());

        // Update traffic split
        split.setCurrentPercentage(0);
        split.setTargetPercentage(100);
        split.setCompletedAt(LocalDateTime.now());
        split.setIsActive(false);

        split = trafficSplitRepository.save(split);

        // Delete old blue deployment
        String blueDeploymentName = generateBlueDeploymentName(
                split.getProjectId(), split.getEnvironmentId());
        kubernetesService.deleteDeploymentByName(
                split.getProjectId(), split.getEnvironmentId(), blueDeploymentName);

        log.info("Green deployment promoted to blue successfully");

        return mapTrafficSplitToDTO(split);
    }

    @Transactional
    public void rollbackToBlue(Long trafficSplitId) throws Exception {
        log.info("Rolling back to blue deployment: {}", trafficSplitId);

        TrafficSplit split = trafficSplitRepository.findById(trafficSplitId)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic split not found"));

        // Ensure traffic is on blue
        kubernetesService.switchTrafficToBlue(
                split.getProjectId(), split.getEnvironmentId());

        // Delete green deployment
        String greenDeploymentName = generateGreenDeploymentName(
                split.getProjectId(), split.getEnvironmentId());
        kubernetesService.deleteDeploymentByName(
                split.getProjectId(), split.getEnvironmentId(), greenDeploymentName);

        split.setCompletedAt(LocalDateTime.now());
        split.setIsActive(false);
        trafficSplitRepository.save(split);

        log.info("Rolled back to blue deployment successfully");
    }

    private String generateBlueDeploymentName(Long projectId, Long environmentId) {
        return String.format("project-%d-env-%d-blue", projectId, environmentId);
    }

    private String generateGreenDeploymentName(Long projectId, Long environmentId) {
        return String.format("project-%d-env-%d-green", projectId, environmentId);
    }

    private TrafficSplitDTO mapTrafficSplitToDTO(TrafficSplit split) {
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
                .build();
    }
}

