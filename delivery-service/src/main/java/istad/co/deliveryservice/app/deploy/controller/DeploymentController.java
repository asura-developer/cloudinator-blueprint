package istad.co.deliveryservice.app.deploy.controller;

import istad.co.deliveryservice.app.deploy.dto.CreateDeploymentRequest;
import istad.co.deliveryservice.app.deploy.dto.DeploymentDTO;
import istad.co.deliveryservice.app.deploy.dto.DeploymentLogsDTO;
import istad.co.deliveryservice.app.deploy.service.DeploymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/deployments")
@RequiredArgsConstructor
public class DeploymentController {

    private final DeploymentService deploymentService;

    @PostMapping
    public ResponseEntity<DeploymentDTO> createDeployment(
            @Valid @RequestBody CreateDeploymentRequest request) {
        DeploymentDTO deployment = deploymentService.createDeployment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(deployment);
    }

    @GetMapping("/{id}")
    public ResponseEntity<DeploymentDTO> getDeployment(@PathVariable Long id) {
        DeploymentDTO deployment = deploymentService.getDeployment(id);
        return ResponseEntity.ok(deployment);
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<Page<DeploymentDTO>> getProjectDeployments(
            @PathVariable Long projectId,
            Pageable pageable) {
        Page<DeploymentDTO> deployments = deploymentService.getProjectDeployments(projectId, pageable);
        return ResponseEntity.ok(deployments);
    }

    @GetMapping("/{id}/logs")
    public ResponseEntity<DeploymentLogsDTO> getDeploymentLogs(@PathVariable Long id) {
        DeploymentLogsDTO logs = deploymentService.getDeploymentLogs(id);
        return ResponseEntity.ok(logs);
    }

    @PostMapping("/{id}/rollback")
    public ResponseEntity<DeploymentDTO> rollbackDeployment(@PathVariable Long id) {
        DeploymentDTO deployment = deploymentService.rollbackDeployment(id);
        return ResponseEntity.status(HttpStatus.CREATED).body(deployment);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelDeployment(@PathVariable Long id) {
        deploymentService.cancelDeployment(id);
        return ResponseEntity.noContent().build();
    }
}

