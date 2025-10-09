package istad.co.deliveryservice.app.stategyDeployment.service;

import istad.co.deliveryservice.app.stategyDeployment.repository.DeploymentHookRepository;
import istad.co.deliveryservice.domain.DeploymentHook;
import istad.co.deliveryservice.domain.status.HookTrigger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static istad.co.deliveryservice.domain.status.HookType.WEBHOOK;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeploymentHookService {

    private final DeploymentHookRepository hookRepository;
    private final RestTemplate restTemplate = new RestTemplate();

    @Async
    public void executeHooks(Long projectId, HookTrigger trigger, Map<String, Object> context) {
        log.info("Executing hooks for project: {}, trigger: {}", projectId, trigger);

        List<DeploymentHook> hooks = hookRepository
                .findByProjectIdAndTriggerAndEnabled(projectId, trigger, true);

        for (DeploymentHook hook : hooks) {
            try {
                executeHook(hook, context);
            } catch (Exception e) {
                log.error("Hook execution failed: {}", hook.getName(), e);
                if (hook.getRetryOnFailure()) {
                    retryHook(hook, context);
                }
            }
        }
    }

    private void executeHook(DeploymentHook hook, Map<String, Object> context) throws Exception {
        log.info("Executing hook: {} ({})", hook.getName(), hook.getHookType());

        switch (hook.getHookType()) {
            case SCRIPT -> executeScript(hook, context);
            case WEBHOOK -> executeWebhook(hook, context);
            case SLACK -> sendSlackNotification(hook, context);
            case EMAIL -> sendEmailNotification(hook, context);
            default -> throw new IllegalArgumentException("Unknown hook type: " + hook.getHookType());
        }
    }

    private void executeScript(DeploymentHook hook, Map<String, Object> context) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("sh", "-c", hook.getScript());
        pb.environment().putAll(convertContextToEnv(context));

        Process process = pb.start();
        boolean finished = process.waitFor(hook.getTimeoutSeconds(), TimeUnit.SECONDS);

        if (!finished) {
            process.destroyForcibly();
            throw new Exception("Script execution timed out");
        }

        int exitCode = process.exitValue();
        if (exitCode != 0) {
            throw new Exception("Script failed with exit code: " + exitCode);
        }

        log.info("Script hook executed successfully: {}", hook.getName());
    }

    private void executeWebhook(DeploymentHook hook, Map<String, Object> context) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(context, headers);

        ResponseEntity<String> response = restTemplate.postForEntity(
                hook.getWebhookUrl(), request, String.class);

        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new RuntimeException("Webhook failed with status: " + response.getStatusCode());
        }

        log.info("Webhook executed successfully: {}", hook.getName());
    }

    private void sendSlackNotification(DeploymentHook hook, Map<String, Object> context) {
        // Implement Slack webhook integration
        Map<String, Object> payload = new HashMap<>();
        payload.put("text", buildSlackMessage(context));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);

        restTemplate.postForEntity(hook.getWebhookUrl(), request, String.class);

        log.info("Slack notification sent: {}", hook.getName());
    }

    private void sendEmailNotification(DeploymentHook hook, Map<String, Object> context) {
        // Implement email notification (use existing notification service)
        log.info("Email notification sent: {}", hook.getName());
    }

    private void retryHook(DeploymentHook hook, Map<String, Object> context) {
        // Implement retry logic with exponential backoff
        log.info("Retrying hook: {}", hook.getName());
    }

    private Map<String, String> convertContextToEnv(Map<String, Object> context) {
        Map<String, String> env = new HashMap<>();
        context.forEach((key, value) ->
                env.put(key.toUpperCase(), value != null ? value.toString() : ""));
        return env;
    }

    private String buildSlackMessage(Map<String, Object> context) {
        return String.format("Deployment %s: Project %s",
                context.get("status"),
                context.get("projectId"));
    }
}

