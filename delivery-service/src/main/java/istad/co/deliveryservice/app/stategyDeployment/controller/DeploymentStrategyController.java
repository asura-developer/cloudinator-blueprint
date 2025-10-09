package istad.co.deliveryservice.app.stategyDeployment.controller;

import istad.co.deliveryservice.app.stategyDeployment.dto.CreateStrategyRequest;
import istad.co.deliveryservice.app.stategyDeployment.dto.DeploymentStrategyDTO;
import istad.co.deliveryservice.app.stategyDeployment.service.DeploymentStrategyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/deployment-strategies")
@RequiredArgsConstructor
@Slf4j
public class DeploymentStrategyController {

    private final DeploymentStrategyService strategyService;

    @PostMapping
    public ResponseEntity<DeploymentStrategyDTO> createStrategy(
            @Valid @RequestBody CreateStrategyRequest request) {
        DeploymentStrategyDTO strategy = strategyService.createStrategy(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(strategy);
    }

    @GetMapping("/project/{projectId}/environment/{environmentId}")
    public ResponseEntity<DeploymentStrategyDTO> getProjectStrategy(
            @PathVariable Long projectId,
            @PathVariable Long environmentId) {
        DeploymentStrategyDTO strategy = strategyService.getProjectStrategy(
                projectId, environmentId);
        return ResponseEntity.ok(strategy);
    }

    @PutMapping("/{id}")
    public ResponseEntity<DeploymentStrategyDTO> updateStrategy(
            @PathVariable Long id,
            @Valid @RequestBody CreateStrategyRequest request) {
        DeploymentStrategyDTO strategy = strategyService.updateStrategy(id, request);
        return ResponseEntity.ok(strategy);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStrategy(@PathVariable Long id) {
        strategyService.deleteStrategy(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<List<DeploymentStrategyDTO>> getProjectStrategies(
            @PathVariable Long projectId) {
        List<DeploymentStrategyDTO> strategies = strategyService.getProjectStrategies(projectId);
        return ResponseEntity.ok(strategies);
    }
}

