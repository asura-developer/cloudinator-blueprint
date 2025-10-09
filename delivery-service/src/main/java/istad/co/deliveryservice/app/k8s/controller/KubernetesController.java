package istad.co.deliveryservice.app.k8s.controller;

import istad.co.deliveryservice.app.k8s.service.KubernetesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/kubernetes")
@RequiredArgsConstructor
@Slf4j
public class KubernetesController {

    private final KubernetesService kubernetesService;

    @PostMapping("/deploy-database")
    public ResponseEntity<Void> deployDatabase(
            @RequestParam String namespace,
            @RequestParam String name,
            @RequestParam String databaseType,
            @RequestBody Map<String, Object> config) {
        try {
            kubernetesService.deployDatabase(namespace, name, databaseType, config);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to deploy database", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @DeleteMapping("/database")
    public ResponseEntity<Void> deleteDatabase(
            @RequestParam String namespace,
            @RequestParam String name) {
        try {
            kubernetesService.deleteDatabase(namespace, name);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("Failed to delete database", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/database/status")
    public ResponseEntity<Map<String, Object>> getDatabaseStatus(
            @RequestParam String namespace,
            @RequestParam String name) {
        try {
            Map<String, Object> status = kubernetesService.getDatabaseStatus(namespace, name);
            return ResponseEntity.ok(status);
        } catch (Exception e) {
            log.error("Failed to get database status", e);
            return ResponseEntity.internalServerError().build();
        }
    }
}
