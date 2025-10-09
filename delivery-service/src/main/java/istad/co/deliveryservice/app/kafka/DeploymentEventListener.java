package istad.co.deliveryservice.app.kafka;

import istad.co.deliveryservice.app.stategyDeployment.service.DeploymentAnalyticsService;
import istad.co.deliveryservice.app.stategyDeployment.service.DeploymentHookService;
import istad.co.deliveryservice.domain.status.HookTrigger;
import istad.co.deliveryservice.event.DeploymentEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class DeploymentEventListener {

    private final DeploymentAnalyticsService analyticsService;
    private final DeploymentHookService hookService;

    @KafkaListener(topics = "deployment-events", groupId = "analytics-group")
    public void handleDeploymentEvent(DeploymentEvent event) {
        log.info("Received deployment event: {}", event.getEventType());

        try {
            switch (event.getEventType()) {
                case "deployment.completed" -> {
                    // Capture analytics
                    analyticsService.captureDeploymentMetrics(event.getDeploymentId());

                    // Execute post-deploy hooks
                    Map<String, Object> context = new HashMap<>();
                    context.put("deploymentId", event.getDeploymentId());
                    context.put("projectId", event.getProjectId());
                    context.put("status", "success");
                    hookService.executeHooks(event.getProjectId(),
                            HookTrigger.POST_DEPLOY, context);
                    hookService.executeHooks(event.getProjectId(),
                            HookTrigger.ON_SUCCESS, context);
                }
                case "deployment.failed" -> {
                    // Execute failure hooks
                    Map<String, Object> context = new HashMap<>();
                    context.put("deploymentId", event.getDeploymentId());
                    context.put("projectId", event.getProjectId());
                    context.put("status", "failed");
                    hookService.executeHooks(event.getProjectId(),
                            HookTrigger.ON_FAILURE, context);
                }
                case "deployment.rollback.completed" -> {
                    // Execute rollback hooks
                    Map<String, Object> context = new HashMap<>();
                    context.put("deploymentId", event.getDeploymentId());
                    context.put("projectId", event.getProjectId());
                    context.put("status", "rollback");
                    hookService.executeHooks(event.getProjectId(),
                            HookTrigger.ON_ROLLBACK, context);
                }
            }
        } catch (Exception e) {
            log.error("Failed to process deployment event", e);
        }
    }
}
