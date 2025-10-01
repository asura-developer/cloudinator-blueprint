package istad.co.deliveryservice.app.webhook.service;

import istad.co.deliveryservice.app.deploy.dto.CreateDeploymentRequest;
import istad.co.deliveryservice.app.deploy.dto.GitWebhookPayload;
import istad.co.deliveryservice.app.deploy.service.DeploymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookService {

    private final DeploymentService deploymentService;

    public void handleGitHubWebhook(GitWebhookPayload payload, Long projectId, Long userId) {
        log.info("Processing GitHub webhook for project: {}", projectId);

        // Extract branch from ref (refs/heads/main -> main)
        String branch = payload.getRef().replace("refs/heads/", "");

        // Create deployment request
        CreateDeploymentRequest request = CreateDeploymentRequest.builder()
                .projectId(projectId)
                .environmentId(1L) // Determine based on branch
                .userId(userId)
                .commitSha(payload.getHeadCommit().getId())
                .branch(branch)
                .forceRebuild(false)
                .build();

        deploymentService.createDeployment(request);

        log.info("Deployment triggered via webhook for commit: {}", payload.getHeadCommit().getId());
    }
}
