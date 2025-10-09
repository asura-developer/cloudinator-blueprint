package istad.co.deliveryservice.app.preview.service;

import istad.co.deliveryservice.app.deploy.dto.CreateDeploymentRequest;
import istad.co.deliveryservice.app.deploy.dto.DeploymentDTO;
import istad.co.deliveryservice.app.deploy.service.DeploymentService;
import istad.co.deliveryservice.app.k8s.service.KubernetesService;
import istad.co.deliveryservice.app.preview.dto.CreatePreviewRequest;
import istad.co.deliveryservice.app.preview.dto.PreviewDeploymentDTO;
import istad.co.deliveryservice.app.preview.repository.PreviewDeploymentRepository;
import istad.co.deliveryservice.domain.PreviewDeployment;
import istad.co.deliveryservice.domain.status.PreviewStatus;
import istad.co.deliveryservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PreviewDeploymentService {

    private final PreviewDeploymentRepository previewRepository;
    private final DeploymentService deploymentService;
    private final KubernetesService kubernetesService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${preview.base-domain:preview.paas.local}")
    private String previewBaseDomain;

    @Transactional
    public PreviewDeploymentDTO createPreviewDeployment(CreatePreviewRequest request) {
        log.info("Creating preview deployment for project: {}, branch: {}",
                request.getProjectId(), request.getBranchName());

        // Check if preview already exists for this branch
        Optional<PreviewDeployment> existingPreview = previewRepository
                .findByProjectIdAndBranchNameAndStatusNot(
                        request.getProjectId(),
                        request.getBranchName(),
                        PreviewStatus.DELETED
                );

        if (existingPreview.isPresent()) {
            log.info("Preview deployment already exists, updating...");
            return updateExistingPreview(existingPreview.get(), request);
        }

        // Create preview deployment
        PreviewDeployment preview = PreviewDeployment.builder()
                .projectId(request.getProjectId())
                .branchName(request.getBranchName())
                .pullRequestNumber(request.getPullRequestNumber())
                .status(PreviewStatus.PENDING)
                .isProtected(request.getIsProtected())
                .createdBy(request.getUserId())
                .build();

        preview = previewRepository.save(preview);

        // Create actual deployment
        CreateDeploymentRequest deploymentRequest = CreateDeploymentRequest.builder()
                .projectId(request.getProjectId())
                .environmentId(getPreviewEnvironmentId())
                .userId(request.getUserId())
                .commitSha(request.getCommitSha())
                .branch(request.getBranchName())
                .build();

        DeploymentDTO deployment = deploymentService.createDeployment(deploymentRequest);
        preview.setDeploymentId(deployment.getId());

        // Generate preview URL
        String previewUrl = generatePreviewUrl(request.getProjectId(), request.getBranchName());
        preview.setPreviewUrl(previewUrl);
        preview.setStatus(PreviewStatus.BUILDING);

        preview = previewRepository.save(preview);

        publishPreviewEvent("preview.created", preview);

        return mapToDTO(preview);
    }

    @Transactional
    public void deletePreviewDeployment(Long previewId) {
        log.info("Deleting preview deployment: {}", previewId);

        PreviewDeployment preview = previewRepository.findById(previewId)
                .orElseThrow(() -> new ResourceNotFoundException("Preview deployment not found"));

        try {
            // Delete Kubernetes resources
            kubernetesService.deleteDeployment(
                    preview.getProjectId(),
                    getPreviewEnvironmentId()
            );

            preview.setStatus(PreviewStatus.DELETED);
            previewRepository.save(preview);

            publishPreviewEvent("preview.deleted", preview);

        } catch (Exception e) {
            log.error("Failed to delete preview deployment", e);
            throw new RuntimeException("Failed to delete preview deployment", e);
        }
    }

    @Scheduled(cron = "0 0 * * * ?") // Every hour
    @Transactional
    public void cleanupExpiredPreviews() {
        log.info("Cleaning up expired preview deployments");

        LocalDateTime now = LocalDateTime.now();
        List<PreviewDeployment> expiredPreviews = previewRepository
                .findByStatusAndExpiresAtBefore(PreviewStatus.READY, now);

        for (PreviewDeployment preview : expiredPreviews) {
            try {
                deletePreviewDeployment(preview.getId());
                log.info("Cleaned up expired preview: {}", preview.getId());
            } catch (Exception e) {
                log.error("Failed to cleanup preview: {}", preview.getId(), e);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<PreviewDeploymentDTO> getProjectPreviews(Long projectId) {
        return previewRepository.findByProjectIdAndStatusNot(projectId, PreviewStatus.DELETED)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    private PreviewDeploymentDTO updateExistingPreview(PreviewDeployment preview,
                                                       CreatePreviewRequest request) {
        // Trigger new deployment for existing preview
        CreateDeploymentRequest deploymentRequest = CreateDeploymentRequest.builder()
                .projectId(request.getProjectId())
                .environmentId(getPreviewEnvironmentId())
                .userId(request.getUserId())
                .commitSha(request.getCommitSha())
                .branch(request.getBranchName())
                .build();

        DeploymentDTO deployment = deploymentService.createDeployment(deploymentRequest);
        preview.setDeploymentId(deployment.getId());
        preview.setStatus(PreviewStatus.BUILDING);
        preview.setUpdatedAt(LocalDateTime.now());

        preview = previewRepository.save(preview);

        publishPreviewEvent("preview.updated", preview);

        return mapToDTO(preview);
    }

    private Long getPreviewEnvironmentId() {
        return 999L; // Special environment ID for previews
    }

    private String generatePreviewUrl(Long projectId, String branchName) {
        String sanitizedBranch = branchName
                .replaceAll("[^a-zA-Z0-9-]", "-")
                .toLowerCase();
        return String.format("https://%s-project-%d.%s",
                sanitizedBranch, projectId, previewBaseDomain);
    }

    private void publishPreviewEvent(String eventType, PreviewDeployment preview) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventType", eventType);
        event.put("previewId", preview.getId());
        event.put("projectId", preview.getProjectId());
        event.put("branchName", preview.getBranchName());
        event.put("timestamp", LocalDateTime.now());

        kafkaTemplate.send("deployment-events", event);
    }

    private PreviewDeploymentDTO mapToDTO(PreviewDeployment preview) {
        return PreviewDeploymentDTO.builder()
                .id(preview.getId())
                .projectId(preview.getProjectId())
                .deploymentId(preview.getDeploymentId())
                .pullRequestNumber(preview.getPullRequestNumber())
                .branchName(preview.getBranchName())
                .previewUrl(preview.getPreviewUrl())
                .status(preview.getStatus())
                .expiresAt(preview.getExpiresAt())
                .isProtected(preview.getIsProtected())
                .createdBy(preview.getCreatedBy())
                .createdAt(preview.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public PreviewDeploymentDTO getPreviewDeployment(Long id) {
        PreviewDeployment preview = previewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Preview deployment not found"));
        return mapToDTO(preview);
    }

    @Transactional
    public PreviewDeploymentDTO extendExpiry(Long id, Integer days) {
        log.info("Extending preview expiry: {}, days: {}", id, days);

        PreviewDeployment preview = previewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Preview deployment not found"));

        preview.setExpiresAt(preview.getExpiresAt().plusDays(days));
        preview = previewRepository.save(preview);

        return mapToDTO(preview);
    }

}

