package istad.co.deliveryservice.app.stategyDeployment.controller;

import istad.co.deliveryservice.app.stategyDeployment.dto.CreateHookRequest;
import istad.co.deliveryservice.app.stategyDeployment.dto.DeploymentHookDTO;
import istad.co.deliveryservice.app.stategyDeployment.repository.DeploymentHookRepository;
import istad.co.deliveryservice.app.stategyDeployment.service.DeploymentHookService;
import istad.co.deliveryservice.domain.DeploymentHook;
import istad.co.deliveryservice.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/deployment-hooks")
@RequiredArgsConstructor
@Slf4j
public class DeploymentHookController {

    private final DeploymentHookService hookService;
    private final DeploymentHookRepository hookRepository;

    @PostMapping
    public ResponseEntity<DeploymentHookDTO> createHook(
            @Valid @RequestBody CreateHookRequest request) {
        DeploymentHook hook = DeploymentHook.builder()
                .projectId(request.getProjectId())
                .name(request.getName())
                .hookType(request.getHookType())
                .trigger(request.getTrigger())
                .script(request.getScript())
                .webhookUrl(request.getWebhookUrl())
                .timeoutSeconds(request.getTimeoutSeconds())
                .retryOnFailure(request.getRetryOnFailure())
                .enabled(request.getEnabled())
                .build();

        hook = hookRepository.save(hook);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToDTO(hook));
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<List<DeploymentHookDTO>> getProjectHooks(
            @PathVariable Long projectId) {
        List<DeploymentHook> hooks = hookRepository.findByProjectId(projectId);
        List<DeploymentHookDTO> hookDTOs = hooks.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
        return ResponseEntity.ok(hookDTOs);
    }

    @GetMapping("/{id}")
    public ResponseEntity<DeploymentHookDTO> getHook(@PathVariable Long id) {
        DeploymentHook hook = hookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hook not found"));
        return ResponseEntity.ok(mapToDTO(hook));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DeploymentHookDTO> updateHook(
            @PathVariable Long id,
            @Valid @RequestBody CreateHookRequest request) {
        DeploymentHook hook = hookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hook not found"));

        hook.setName(request.getName());
        hook.setHookType(request.getHookType());
        hook.setTrigger(request.getTrigger());
        hook.setScript(request.getScript());
        hook.setWebhookUrl(request.getWebhookUrl());
        hook.setTimeoutSeconds(request.getTimeoutSeconds());
        hook.setRetryOnFailure(request.getRetryOnFailure());
        hook.setEnabled(request.getEnabled());

        hook = hookRepository.save(hook);
        return ResponseEntity.ok(mapToDTO(hook));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteHook(@PathVariable Long id) {
        hookRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/toggle")
    public ResponseEntity<DeploymentHookDTO> toggleHook(@PathVariable Long id) {
        DeploymentHook hook = hookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hook not found"));

        hook.setEnabled(!hook.getEnabled());
        hook = hookRepository.save(hook);

        return ResponseEntity.ok(mapToDTO(hook));
    }

    @PostMapping("/{id}/test")
    public ResponseEntity<Map<String, Object>> testHook(@PathVariable Long id) {
        DeploymentHook hook = hookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hook not found"));

        Map<String, Object> testContext = new HashMap<>();
        testContext.put("projectId", hook.getProjectId());
        testContext.put("hookName", hook.getName());
        testContext.put("testMode", true);
        testContext.put("timestamp", LocalDateTime.now());

        try {
            hookService.executeHooks(hook.getProjectId(), hook.getTrigger(), testContext);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Hook executed successfully");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    private DeploymentHookDTO mapToDTO(DeploymentHook hook) {
        return DeploymentHookDTO.builder()
                .id(hook.getId())
                .projectId(hook.getProjectId())
                .name(hook.getName())
                .hookType(hook.getHookType())
                .trigger(hook.getTrigger())
                .script(hook.getScript())
                .webhookUrl(hook.getWebhookUrl())
                .timeoutSeconds(hook.getTimeoutSeconds())
                .retryOnFailure(hook.getRetryOnFailure())
                .enabled(hook.getEnabled())
                .createdAt(hook.getCreatedAt())
                .build();
    }
}
