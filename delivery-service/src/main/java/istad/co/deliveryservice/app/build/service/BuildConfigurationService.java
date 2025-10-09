package istad.co.deliveryservice.app.build.service;

import istad.co.deliveryservice.app.build.dto.BuildCacheStatsDTO;
import istad.co.deliveryservice.app.build.dto.BuildConfigurationDTO;
import istad.co.deliveryservice.app.build.dto.UpdateBuildConfigRequest;
import istad.co.deliveryservice.app.build.repository.BuildCacheRepository;
import istad.co.deliveryservice.app.build.repository.BuildConfigurationRepository;
import istad.co.deliveryservice.domain.BuildCache;
import istad.co.deliveryservice.domain.BuildConfiguration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class BuildConfigurationService {

    private final BuildConfigurationRepository configRepository;
    private final BuildCacheRepository cacheRepository;

    @Transactional(readOnly = true)
    public BuildConfigurationDTO getProjectConfig(Long projectId) {
        BuildConfiguration config = configRepository.findByProjectId(projectId)
                .orElseGet(() -> createDefaultConfig(projectId));
        return mapToDTO(config);
    }

    @Transactional
    public BuildConfigurationDTO updateConfig(Long projectId, UpdateBuildConfigRequest request) {
        BuildConfiguration config = configRepository.findByProjectId(projectId)
                .orElseGet(() -> createDefaultConfig(projectId));

        if (request.getCacheEnabled() != null) {
            config.setCacheEnabled(request.getCacheEnabled());
        }
        if (request.getParallelBuilds() != null) {
            config.setParallelBuilds(request.getParallelBuilds());
        }
        if (request.getDockerfilePath() != null) {
            config.setDockerfilePath(request.getDockerfilePath());
        }
        if (request.getTargetStage() != null) {
            config.setTargetStage(request.getTargetStage());
        }
        if (request.getCompressLayers() != null) {
            config.setCompressLayers(request.getCompressLayers());
        }
        if (request.getPreBuildScript() != null) {
            config.setPreBuildScript(request.getPreBuildScript());
        }
        if (request.getPostBuildScript() != null) {
            config.setPostBuildScript(request.getPostBuildScript());
        }

        config = configRepository.save(config);
        log.info("Updated build configuration for project: {}", projectId);

        return mapToDTO(config);
    }

    @Transactional(readOnly = true)
    public BuildCacheStatsDTO getCacheStats() {
        Long totalEntries = cacheRepository.count();
        Long totalSize = cacheRepository.getTotalCacheSize();

        return BuildCacheStatsDTO.builder()
                .totalCacheEntries(totalEntries)
                .totalCacheSizeBytes(totalSize != null ? totalSize : 0L)
                .totalCacheSizeMB(totalSize != null ? totalSize / (1024 * 1024) : 0L)
                .build();
    }

    @Transactional
    public void clearAllCache() {
        log.info("Clearing all build cache");
        cacheRepository.deleteAll();
    }

    @Transactional
    public void clearProjectCache(Long projectId) {
        log.info("Clearing cache for project: {}", projectId);
        List<BuildCache> projectCaches = cacheRepository.findByProjectId(projectId);
        cacheRepository.deleteAll(projectCaches);
    }

    private BuildConfiguration createDefaultConfig(Long projectId) {
        BuildConfiguration config = BuildConfiguration.builder()
                .projectId(projectId)
                .cacheEnabled(true)
                .parallelBuilds(false)
                .dockerfilePath("Dockerfile")
                .dockerContext(".")
                .compressLayers(true)
                .removeCacheAfterBuild(false)
                .useBuildkit(true)
                .build();

        return configRepository.save(config);
    }

    private BuildConfigurationDTO mapToDTO(BuildConfiguration config) {
        return BuildConfigurationDTO.builder()
                .id(config.getId())
                .projectId(config.getProjectId())
                .cacheEnabled(config.getCacheEnabled())
                .parallelBuilds(config.getParallelBuilds())
                .dockerfilePath(config.getDockerfilePath())
                .dockerContext(config.getDockerContext())
                .targetStage(config.getTargetStage())
                .compressLayers(config.getCompressLayers())
                .useBuildkit(config.getUseBuildkit())
                .preBuildScript(config.getPreBuildScript())
                .postBuildScript(config.getPostBuildScript())
                .build();
    }
}

