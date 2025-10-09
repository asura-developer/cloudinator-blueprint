package istad.co.databaseservice.app.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@FeignClient(name = "delivery-service", path = "/api/v1/kubernetes")
public interface KubernetesServiceClient {

    @PostMapping("/deploy-database")
    void deployDatabase(
            @RequestParam String namespace,
            @RequestParam String name,
            @RequestParam String databaseType,
            @RequestBody Map<String, Object> config
    );

    @DeleteMapping("/database")
    void deleteDatabase(
            @RequestParam String namespace,
            @RequestParam String name
    );

    @GetMapping("/database/status")
    Map<String, Object> getDatabaseStatus(
            @RequestParam String namespace,
            @RequestParam String name
    );

}
