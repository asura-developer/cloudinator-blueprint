package istad.co.deliveryservice.app.stategyDeployment.controller;

import istad.co.deliveryservice.app.stategyDeployment.dto.StartCanaryRequest;
import istad.co.deliveryservice.app.stategyDeployment.dto.TrafficSplitDTO;
import istad.co.deliveryservice.app.stategyDeployment.service.CanaryDeploymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/canary")
@RequiredArgsConstructor
@Slf4j
public class CanaryDeploymentController {

    private final CanaryDeploymentService canaryService;

    @PostMapping("/start")
    public ResponseEntity<TrafficSplitDTO> startCanaryDeployment(
            @Valid @RequestBody StartCanaryRequest request) {
        try {
            TrafficSplitDTO split = canaryService.startCanaryDeployment(
                    request.getProjectId(),
                    request.getEnvironmentId(),
                    request.getDockerImage()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(split);
        } catch (Exception e) {
            log.error("Failed to start canary deployment", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/{trafficSplitId}/increment")
    public ResponseEntity<TrafficSplitDTO> incrementCanaryTraffic(
            @PathVariable Long trafficSplitId) {
        try {
            TrafficSplitDTO split = canaryService.manualIncrement(trafficSplitId);
            return ResponseEntity.ok(split);
        } catch (Exception e) {
            log.error("Failed to increment canary traffic", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/{trafficSplitId}/promote")
    public ResponseEntity<TrafficSplitDTO> promoteCanary(@PathVariable Long trafficSplitId) {
        try {
            TrafficSplitDTO split = canaryService.promoteCanary(trafficSplitId);
            return ResponseEntity.ok(split);
        } catch (Exception e) {
            log.error("Failed to promote canary", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/{trafficSplitId}/rollback")
    public ResponseEntity<Void> rollbackCanary(@PathVariable Long trafficSplitId) {
        try {
            canaryService.rollbackCanary(trafficSplitId);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("Failed to rollback canary", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/{trafficSplitId}/status")
    public ResponseEntity<TrafficSplitDTO> getCanaryStatus(@PathVariable Long trafficSplitId) {
        TrafficSplitDTO split = canaryService.getCanaryStatus(trafficSplitId);
        return ResponseEntity.ok(split);
    }
}

