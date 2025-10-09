package istad.co.deliveryservice.app.build.controller;

import istad.co.deliveryservice.app.build.dto.BuildCacheStatsDTO;
import istad.co.deliveryservice.app.build.dto.BuildConfigurationDTO;
import istad.co.deliveryservice.app.build.dto.UpdateBuildConfigRequest;
import istad.co.deliveryservice.app.build.service.BuildConfigurationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/build-config")
@RequiredArgsConstructor
public class BuildConfigurationController {

    private final BuildConfigurationService configService;

    @GetMapping("/project/{projectId}")
    public ResponseEntity<BuildConfigurationDTO> getProjectBuildConfig(@PathVariable Long projectId) {
        BuildConfigurationDTO config = configService.getProjectConfig(projectId);
        return ResponseEntity.ok(config);
    }

    @PutMapping("/project/{projectId}")
    public ResponseEntity<BuildConfigurationDTO> updateBuildConfig(
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateBuildConfigRequest request) {
        BuildConfigurationDTO config = configService.updateConfig(projectId, request);
        return ResponseEntity.ok(config);
    }

    @GetMapping("/cache/stats")
    public ResponseEntity<BuildCacheStatsDTO> getCacheStats() {
        BuildCacheStatsDTO stats = configService.getCacheStats();
        return ResponseEntity.ok(stats);
    }

    @DeleteMapping("/cache/clear")
    public ResponseEntity<Void> clearCache() {
        configService.clearAllCache();
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/cache/project/{projectId}")
    public ResponseEntity<Void> clearProjectCache(@PathVariable Long projectId) {
        configService.clearProjectCache(projectId);
        return ResponseEntity.noContent().build();
    }
}
