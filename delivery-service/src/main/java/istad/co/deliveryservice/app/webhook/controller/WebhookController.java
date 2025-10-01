package istad.co.deliveryservice.app.webhook.controller;

import istad.co.deliveryservice.app.deploy.dto.GitWebhookPayload;
import istad.co.deliveryservice.app.webhook.service.WebhookService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private final WebhookService webhookService;

    @PostMapping("/github/{projectId}")
    public ResponseEntity<Void> handleGitHubWebhook(
            @PathVariable Long projectId,
            @RequestBody GitWebhookPayload payload,
            @RequestParam Long userId) {
        webhookService.handleGitHubWebhook(payload, projectId, userId);
        return ResponseEntity.ok().build();
    }
}

