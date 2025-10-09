package istad.co.deliveryservice.app.stategyDeployment.controller;

import istad.co.deliveryservice.app.stategyDeployment.dto.StartBlueGreenRequest;
import istad.co.deliveryservice.app.stategyDeployment.dto.TrafficSplitDTO;
import istad.co.deliveryservice.app.stategyDeployment.service.BlueGreenDeploymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/blue-green")
@RequiredArgsConstructor
@Slf4j
public class BlueGreenDeploymentController {

    private final BlueGreenDeploymentService blueGreenService;

    @PostMapping("/start")
    public ResponseEntity<TrafficSplitDTO> startBlueGreenDeployment(
            @Valid @RequestBody StartBlueGreenRequest request) {
        try {
            TrafficSplitDTO split = blueGreenService.startBlueGreenDeployment(
                    request.getProjectId(),
                    request.getEnvironmentId(),
                    request.getDockerImage()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(split);
        } catch (Exception e) {
            log.error("Failed to start blue-green deployment", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/{trafficSplitId}/promote")
    public ResponseEntity<TrafficSplitDTO> promoteGreenToBlue(
            @PathVariable Long trafficSplitId) {
        try {
            TrafficSplitDTO split = blueGreenService.promoteGreenToBlue(trafficSplitId);
            return ResponseEntity.ok(split);
        } catch (Exception e) {
            log.error("Failed to promote green deployment", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/{trafficSplitId}/rollback")
    public ResponseEntity<Void> rollbackToBlue(@PathVariable Long trafficSplitId) {
        try {
            blueGreenService.rollbackToBlue(trafficSplitId);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("Failed to rollback to blue", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}

