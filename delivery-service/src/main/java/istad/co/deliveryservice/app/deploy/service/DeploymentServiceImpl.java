package istad.co.deliveryservice.app.deploy.service;

import istad.co.deliveryservice.app.build.service.BuildService;
import istad.co.deliveryservice.app.buildQueueService.service.BuildQueueService;
import istad.co.deliveryservice.app.client.project.ProjectServiceClient;
import istad.co.deliveryservice.app.client.project.dto.ProjectInfo;
import istad.co.deliveryservice.app.deploy.dto.CreateDeploymentRequest;
import istad.co.deliveryservice.app.deploy.dto.DeploymentDTO;
import istad.co.deliveryservice.app.deploy.dto.DeploymentLogsDTO;
import istad.co.deliveryservice.app.deploy.dto.DeploymentStepDTO;
import istad.co.deliveryservice.app.deploy.repository.DeploymentRepository;
import istad.co.deliveryservice.app.deploy.repository.DeploymentStepRepository;
import istad.co.deliveryservice.app.k8s.service.KubernetesService;
import istad.co.deliveryservice.app.nexus.service.NexusService;
import istad.co.deliveryservice.app.stategyDeployment.repository.DeploymentStrategyRepository;
import istad.co.deliveryservice.app.stategyDeployment.service.BlueGreenDeploymentService;
import istad.co.deliveryservice.app.stategyDeployment.service.CanaryDeploymentService;
import istad.co.deliveryservice.app.stategyDeployment.service.DeploymentHookService;
import istad.co.deliveryservice.app.stategyDeployment.service.DeploymentStrategyService;
import istad.co.deliveryservice.domain.Deployment;
import istad.co.deliveryservice.domain.DeploymentStep;
import istad.co.deliveryservice.domain.DeploymentStrategy;
import istad.co.deliveryservice.domain.status.BuildPriority;
import istad.co.deliveryservice.domain.status.DeploymentStatus;
import istad.co.deliveryservice.domain.status.HookTrigger;
import istad.co.deliveryservice.domain.status.StepStatus;
import istad.co.deliveryservice.event.DeploymentEvent;
import istad.co.deliveryservice.exception.BuildException;
import istad.co.deliveryservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeploymentServiceImpl implements DeploymentService {

    private final DeploymentRepository deploymentRepository;
    private final DeploymentStepRepository deploymentStepRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final BuildService buildService;
    private final BuildQueueService buildQueueService;
    private final KubernetesService kubernetesService;
    private final NexusService nexusService;
    private final ProjectServiceClient projectServiceClient;
    private final CanaryDeploymentService canaryService;
    private final BlueGreenDeploymentService blueGreenService;
    private final DeploymentStrategyService strategyService;
    private final DeploymentStrategyRepository strategyRepository;
    private final DeploymentHookService hookService;

    private static final String DEPLOYMENT_EVENTS_TOPIC = "deployment-events";
    private static final String WORKSPACE_BASE_PATH = "/tmp/paas-workspaces";

    @Override
    @Transactional
    public DeploymentDTO createDeployment(CreateDeploymentRequest request) {
        log.info("Creating deployment for project: {}, environment: {}",
                request.getProjectId(), request.getEnvironmentId());

        ProjectInfo projectInfo = projectServiceClient.getProjectInfo(request.getProjectId());

        Deployment deployment = Deployment.builder()
                .projectId(request.getProjectId())
                .environmentId(request.getEnvironmentId())
                .userId(request.getUserId())
                .status(DeploymentStatus.PENDING)
                .repositoryUrl(projectInfo.getRepositoryUrl())
                .commitSha(request.getCommitSha())
                .branch(request.getBranch() != null ? request.getBranch() : projectInfo.getDefaultBranch())
                .projectType(projectInfo.getFramework())
                .buildCommand(projectInfo.getBuildCommand())
                .outputDirectory(projectInfo.getOutputDirectory())
                .isProduction(false)
                .isRollback(false)
                .build();

        deployment = deploymentRepository.save(deployment);
        createDeploymentSteps(deployment);

        BuildPriority priority = determinePriority(deployment);
        buildQueueService.enqueue(deployment, priority);

        publishDeploymentEvent("deployment.triggered", deployment);
        processDeploymentAsync(deployment.getId());

        log.info("Deployment created successfully: {}", deployment.getId());
        return mapToDTO(deployment);
    }

    @Async("taskExecutor")
    public void processDeploymentAsync(Long deploymentId) {
        try {
            processDeployment(deploymentId);
        } catch (Exception e) {
            log.error("Deployment failed: {}", deploymentId, e);
            handleDeploymentFailure(deploymentId, e.getMessage());
        }
    }

    @Transactional
    protected void processDeployment(Long deploymentId) {
        Deployment deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment not found"));

        log.info("Starting deployment process: {}", deploymentId);

        deployment.setStatus(DeploymentStatus.BUILDING);
        deployment.setBuildStartTime(LocalDateTime.now());
        deploymentRepository.save(deployment);
        publishDeploymentEvent("deployment.started", deployment);

        List<DeploymentStep> steps = deploymentStepRepository
                .findByDeploymentIdOrderByStepOrder(deploymentId);

        File workspace = null;
        StringBuilder buildLogs = new StringBuilder();

        try {
            for (DeploymentStep step : steps) {
                workspace = executeStep(step, deployment, workspace, buildLogs);

                if (step.getStatus() == StepStatus.FAILED) {
                    throw new BuildException("Step failed: " + step.getStepName());
                }
            }

            String logsUrl = nexusService.uploadBuildLogs(
                    buildLogs.toString(),
                    deployment.getProjectId().toString(),
                    deployment.getId().toString()
            );
            deployment.setBuildLogsUrl(logsUrl);

            deployment.setStatus(DeploymentStatus.READY);
            deployment.setDeployEndTime(LocalDateTime.now());
            deployment.setDeploymentUrl(generateDeploymentUrl(deployment));
            deploymentRepository.save(deployment);

            publishDeploymentEvent("deployment.completed", deployment);
            log.info("Deployment completed successfully: {}", deploymentId);

        } catch (Exception e) {
            log.error("Deployment failed", e);
            handleDeploymentFailure(deploymentId, e.getMessage());
        } finally {
            if (workspace != null && workspace.exists()) {
                buildService.cleanupWorkspace(deployment);
            }
        }
    }

    @Transactional
    protected File executeStep(DeploymentStep step, Deployment deployment,
                               File workspace, StringBuilder buildLogs) {
        log.info("Executing step: {} for deployment: {}", step.getStepName(), deployment.getId());

        step.setStatus(StepStatus.RUNNING);
        step.setStartedAt(LocalDateTime.now());
        deploymentStepRepository.save(step);

        if (workspace == null) {
            workspace = new File(String.format("%s/project-%d/deployment-%d",
                    WORKSPACE_BASE_PATH, deployment.getProjectId(), deployment.getId()));
        }

        try {
            String stepLog = executeStepLogic(step.getStepName(), deployment, workspace, buildLogs);

            step.setStatus(StepStatus.COMPLETED);
            step.setCompletedAt(LocalDateTime.now());
            step.setDurationSeconds(Duration.between(step.getStartedAt(), step.getCompletedAt()).getSeconds());
            step.setLogs(stepLog);

        } catch (Exception e) {
            String errorLog = "Step failed: " + e.getMessage();
            buildLogs.append(errorLog).append("\n");

            step.setStatus(StepStatus.FAILED);
            step.setCompletedAt(LocalDateTime.now());
            step.setDurationSeconds(Duration.between(step.getStartedAt(), step.getCompletedAt()).getSeconds());
            step.setErrorMessage(e.getMessage());
            step.setLogs(errorLog);
            log.error("Step failed: {}", step.getStepName(), e);
        }

        deploymentStepRepository.save(step);
        return workspace;
    }

    private String executeStepLogic(String stepName, Deployment deployment,
                                    File workspace, StringBuilder buildLogs) throws Exception {
        StringBuilder stepLog = new StringBuilder();

        switch (stepName) {
            case "Initialize":
                stepLog.append("Initializing deployment environment...");
                buildLogs.append(stepLog).append("\n");
                Thread.sleep(1000);
                break;

            case "Clone Repository":
                stepLog.append("Cloning repository: ").append(deployment.getRepositoryUrl());
                buildLogs.append(stepLog).append("\n");
                workspace = buildService.cloneRepository(deployment);
                stepLog.append("\nRepository cloned to: ").append(workspace.getAbsolutePath());
                buildLogs.append("Repository cloned to: ").append(workspace.getAbsolutePath()).append("\n");
                break;

            case "Install Dependencies":
                stepLog.append("Installing dependencies for ").append(deployment.getProjectType());
                buildLogs.append(stepLog).append("\n");
                buildService.installDependencies(deployment, workspace);
                stepLog.append("\nDependencies installed successfully");
                buildLogs.append("Dependencies installed successfully\n");
                break;

            case "Run Build":
                stepLog.append("Building project...");
                buildLogs.append(stepLog).append("\n");
                buildService.buildProject(deployment, workspace);
                stepLog.append("\nBuild completed successfully");
                buildLogs.append("Build completed successfully\n");
                break;

            case "Create Docker Image":
                stepLog.append("Creating Docker image...");
                buildLogs.append(stepLog).append("\n");
                String image = buildService.createDockerImage(deployment, workspace);
                deployment.setDockerImage(image);
                deploymentRepository.save(deployment);
                stepLog.append("\nDocker image created: ").append(image);
                buildLogs.append("Docker image created: ").append(image).append("\n");
                break;

            case "Push to Registry":
                stepLog.append("Pushing image to registry...");
                buildLogs.append(stepLog).append("\n");
                buildService.pushToRegistry(deployment.getDockerImage());
                stepLog.append("\nImage pushed successfully");
                buildLogs.append("Image pushed successfully\n");
                break;

            case "Deploy to Kubernetes":
                stepLog.append("Deploying to Kubernetes...");
                buildLogs.append(stepLog).append("\n");
                deployment.setStatus(DeploymentStatus.DEPLOYING);
                deployment.setDeployStartTime(LocalDateTime.now());
                deploymentRepository.save(deployment);

                kubernetesService.deployToKubernetes(
                        deployment.getProjectId(),
                        deployment.getEnvironmentId(),
                        deployment.getDockerImage()
                );
                stepLog.append("\nDeployed to Kubernetes successfully");
                buildLogs.append("Deployed to Kubernetes successfully\n");
                break;

            case "Health Check":
                stepLog.append("Verifying deployment health...");
                buildLogs.append(stepLog).append("\n");
                kubernetesService.verifyDeployment(
                        deployment.getProjectId(),
                        deployment.getEnvironmentId()
                );
                stepLog.append("\nHealth check passed");
                buildLogs.append("Health check passed\n");
                break;

            case "Finalize":
                stepLog.append("Finalizing deployment...");
                buildLogs.append(stepLog).append("\n");
                Thread.sleep(1000);
                stepLog.append("\nDeployment finalized successfully");
                buildLogs.append("Deployment finalized successfully\n");
                break;

            default:
                throw new IllegalArgumentException("Unknown step: " + stepName);
        }

        return stepLog.toString();
    }

    @Override
    @Transactional
    public DeploymentDTO rollbackDeployment(Long deploymentId) {
        log.info("Rolling back deployment: {}", deploymentId);

        Deployment currentDeployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment not found"));

        Optional<Deployment> previousOpt = deploymentRepository
                .findFirstByProjectIdAndEnvironmentIdAndStatusOrderByCreatedAtDesc(
                        currentDeployment.getProjectId(),
                        currentDeployment.getEnvironmentId(),
                        DeploymentStatus.READY
                );

        if (previousOpt.isEmpty()) {
            throw new IllegalStateException("No previous deployment found to rollback to");
        }

        Deployment previous = previousOpt.get();

        Deployment rollback = Deployment.builder()
                .projectId(currentDeployment.getProjectId())
                .environmentId(currentDeployment.getEnvironmentId())
                .userId(currentDeployment.getUserId())
                .status(DeploymentStatus.DEPLOYING)
                .repositoryUrl(previous.getRepositoryUrl())
                .commitSha(previous.getCommitSha())
                .branch(previous.getBranch())
                .projectType(previous.getProjectType())
                .dockerImage(previous.getDockerImage())
                .isProduction(currentDeployment.getIsProduction())
                .isRollback(true)
                .previousDeploymentId(deploymentId)
                .build();

        rollback = deploymentRepository.save(rollback);

        try {
            kubernetesService.deployToKubernetes(
                    rollback.getProjectId(),
                    rollback.getEnvironmentId(),
                    rollback.getDockerImage()
            );

            rollback.setStatus(DeploymentStatus.READY);
            rollback.setDeployEndTime(LocalDateTime.now());
            deploymentRepository.save(rollback);

            publishDeploymentEvent("deployment.rollback.completed", rollback);

        } catch (Exception e) {
            rollback.setStatus(DeploymentStatus.ERROR);
            rollback.setErrorMessage(e.getMessage());
            deploymentRepository.save(rollback);
            throw new RuntimeException("Rollback failed: " + e.getMessage(), e);
        }

        log.info("Rollback deployment created: {}", rollback.getId());
        return mapToDTO(rollback);
    }

    @Override
    @Transactional(readOnly = true)
    public DeploymentDTO getDeployment(Long id) {
        Deployment deployment = deploymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment not found"));
        return mapToDTO(deployment);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DeploymentDTO> getProjectDeployments(Long projectId, Pageable pageable) {
        return deploymentRepository.findByProjectIdOrderByCreatedAtDesc(projectId, pageable)
                .map(this::mapToDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public DeploymentLogsDTO getDeploymentLogs(Long id) {
        Deployment deployment = deploymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment not found"));

        if (deployment.getBuildLogsUrl() != null) {
            try {
                String logsPath = extractNexusPath(deployment.getBuildLogsUrl());
                File logsFile = nexusService.downloadArtifact(logsPath, "/tmp/build-logs.txt");
                String logs = java.nio.file.Files.readString(logsFile.toPath());
                logsFile.delete();

                return DeploymentLogsDTO.builder()
                        .deploymentId(id)
                        .logs(logs)
                        .isComplete(isDeploymentComplete(deployment.getStatus()))
                        .build();
            } catch (Exception e) {
                log.warn("Failed to download logs from Nexus: {}", e.getMessage());
            }
        }

        return buildLogsFromSteps(id, deployment);
    }

    @Override
    @Transactional
    public void cancelDeployment(Long id) {
        log.info("Cancelling deployment: {}", id);

        Deployment deployment = deploymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment not found"));

        if (isDeploymentComplete(deployment.getStatus())) {
            throw new IllegalStateException("Cannot cancel completed deployment");
        }

        deployment.setStatus(DeploymentStatus.CANCELLED);
        deploymentRepository.save(deployment);

        publishDeploymentEvent("deployment.cancelled", deployment);

        log.info("Deployment cancelled: {}", id);
    }

    @Override
    @Transactional
    public DeploymentDTO createDeploymentWithStrategy(CreateDeploymentRequest request) {
        log.info("Creating deployment with strategy for project: {}", request.getProjectId());

        // Get deployment strategy
        DeploymentStrategy strategy = strategyRepository
                .findByProjectIdAndEnvironmentId(request.getProjectId(), request.getEnvironmentId())
                .orElse(null);

        // Create standard deployment
        DeploymentDTO deployment = createDeployment(request);

        // Execute pre-deploy hooks
        Map<String, Object> hookContext = new HashMap<>();
        hookContext.put("deploymentId", deployment.getId());
        hookContext.put("projectId", request.getProjectId());
        hookContext.put("commitSha", request.getCommitSha());
        hookContext.put("branch", request.getBranch());

        hookService.executeHooks(request.getProjectId(), HookTrigger.PRE_DEPLOY, hookContext);

        // Apply deployment strategy
        if (strategy != null) {
            try {
                switch (strategy.getStrategyType()) {
                    case BLUE_GREEN -> {
                        log.info("Applying blue-green deployment strategy");
                        blueGreenService.startBlueGreenDeployment(
                                request.getProjectId(),
                                request.getEnvironmentId(),
                                deployment.getDockerImage()
                        );
                    }
                    case CANARY -> {
                        log.info("Applying canary deployment strategy");
                        canaryService.startCanaryDeployment(
                                request.getProjectId(),
                                request.getEnvironmentId(),
                                deployment.getDockerImage()
                        );
                    }
                    case ROLLING -> log.info("Using default rolling deployment");
                    default -> log.info("Using default deployment strategy");
                }
            } catch (Exception e) {
                log.error("Failed to apply deployment strategy", e);
                throw new RuntimeException("Strategy application failed", e);
            }
        }

        return deployment;
    }


    private void createDeploymentSteps(Deployment deployment) {
        List<String> stepNames = Arrays.asList(
                "Initialize",
                "Clone Repository",
                "Install Dependencies",
                "Run Build",
                "Create Docker Image",
                "Push to Registry",
                "Deploy to Kubernetes",
                "Health Check",
                "Finalize"
        );

        for (int i = 0; i < stepNames.size(); i++) {
            DeploymentStep step = DeploymentStep.builder()
                    .deployment(deployment)
                    .stepName(stepNames.get(i))
                    .stepOrder(i + 1)
                    .status(StepStatus.PENDING)
                    .build();

            deploymentStepRepository.save(step);
        }
    }

    @Transactional
    protected void handleDeploymentFailure(Long deploymentId, String errorMessage) {
        Deployment deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Deployment not found"));

        deployment.setStatus(DeploymentStatus.ERROR);
        deployment.setErrorMessage(errorMessage);
        deployment.setBuildEndTime(LocalDateTime.now());
        deploymentRepository.save(deployment);

        publishDeploymentEvent("deployment.failed", deployment);
        log.error("Deployment failed: {}, error: {}", deploymentId, errorMessage);
    }

    private BuildPriority determinePriority(Deployment deployment) {
        return deployment.getIsProduction() ? BuildPriority.HIGH : BuildPriority.NORMAL;
    }

    private String generateDeploymentUrl(Deployment deployment) {
        return String.format("https://project-%d-env-%d.paas.local",
                deployment.getProjectId(), deployment.getEnvironmentId());
    }

    private String extractNexusPath(String nexusUrl) {
        String[] parts = nexusUrl.split("/repository/[^/]+/");
        return parts.length > 1 ? parts[1] : "";
    }

    private boolean isDeploymentComplete(DeploymentStatus status) {
        return status == DeploymentStatus.READY || status == DeploymentStatus.ERROR;
    }

    private DeploymentLogsDTO buildLogsFromSteps(Long deploymentId, Deployment deployment) {
        StringBuilder logs = new StringBuilder();
        List<DeploymentStep> steps = deploymentStepRepository.findByDeploymentIdOrderByStepOrder(deploymentId);

        for (DeploymentStep step : steps) {
            logs.append("=== ").append(step.getStepName()).append(" ===\n");
            logs.append("Status: ").append(step.getStatus()).append("\n");
            if (step.getLogs() != null) {
                logs.append(step.getLogs()).append("\n");
            }
            if (step.getErrorMessage() != null) {
                logs.append("Error: ").append(step.getErrorMessage()).append("\n");
            }
            logs.append("\n");
        }

        return DeploymentLogsDTO.builder()
                .deploymentId(deploymentId)
                .logs(logs.toString())
                .isComplete(isDeploymentComplete(deployment.getStatus()))
                .build();
    }

    private void publishDeploymentEvent(String eventType, Deployment deployment) {
        DeploymentEvent event = DeploymentEvent.builder()
                .eventType(eventType)
                .deploymentId(deployment.getId())
                .projectId(deployment.getProjectId())
                .environmentId(deployment.getEnvironmentId())
                .userId(deployment.getUserId())
                .status(deployment.getStatus().toString())
                .commitSha(deployment.getCommitSha())
                .timestamp(LocalDateTime.now())
                .build();

        kafkaTemplate.send(DEPLOYMENT_EVENTS_TOPIC, event);
        log.info("Published event: {} for deployment: {}", eventType, deployment.getId());
    }

    private DeploymentDTO mapToDTO(Deployment deployment) {
        List<DeploymentStep> steps = deploymentStepRepository
                .findByDeploymentIdOrderByStepOrder(deployment.getId());

        Long totalDuration = null;
        if (deployment.getBuildStartTime() != null && deployment.getDeployEndTime() != null) {
            totalDuration = Duration.between(
                    deployment.getBuildStartTime(),
                    deployment.getDeployEndTime()
            ).getSeconds();
        }

        return DeploymentDTO.builder()
                .id(deployment.getId())
                .deploymentNumber(deployment.getDeploymentNumber())
                .projectId(deployment.getProjectId())
                .environmentId(deployment.getEnvironmentId())
                .userId(deployment.getUserId())
                .status(deployment.getStatus())
                .commitSha(deployment.getCommitSha())
                .branch(deployment.getBranch())
                .buildStartTime(deployment.getBuildStartTime())
                .buildEndTime(deployment.getBuildEndTime())
                .deployStartTime(deployment.getDeployStartTime())
                .deployEndTime(deployment.getDeployEndTime())
                .totalDurationSeconds(totalDuration)
                .url(deployment.getDeploymentUrl())
                .dockerImage(deployment.getDockerImage())
                .errorMessage(deployment.getErrorMessage())
                .isProductionDeployment(deployment.getIsProduction())
                .isRollback(deployment.getIsRollback())
                .createdAt(deployment.getCreatedAt())
                .updatedAt(deployment.getUpdatedAt())
                .steps(steps.stream().map(this::mapStepToDTO).collect(Collectors.toList()))
                .build();
    }

    private DeploymentStepDTO mapStepToDTO(DeploymentStep step) {
        return DeploymentStepDTO.builder()
                .id(step.getId())
                .stepName(step.getStepName())
                .stepOrder(step.getStepOrder())
                .status(step.getStatus())
                .startedAt(step.getStartedAt())
                .completedAt(step.getCompletedAt())
                .durationSeconds(step.getDurationSeconds())
                .errorMessage(step.getErrorMessage())
                .build();
    }
}