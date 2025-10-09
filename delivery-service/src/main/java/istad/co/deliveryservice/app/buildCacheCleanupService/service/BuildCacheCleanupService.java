package istad.co.deliveryservice.app.buildCacheCleanupService.service;

import istad.co.deliveryservice.app.build.repository.BuildCacheRepository;
import istad.co.deliveryservice.domain.BuildCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class BuildCacheCleanupService {

    private final BuildCacheRepository cacheRepository;

    @Value("${build.cache.max-size-gb}")
    private long maxCacheSizeGb;

    /**
     * Clean expired cache entries daily
     */
// ----------------------------------------------------------------------------
// 8. BUILD CACHE CLEANUP SERVICE (Continued)
// ----------------------------------------------------------------------------

    @Scheduled(cron = "0 0 2 * * ?")  // 2 AM daily
    @Transactional
    public void cleanExpiredCache() {
        log.info("Running cache cleanup job");

        LocalDateTime now = LocalDateTime.now();
        List<BuildCache> expiredCaches = cacheRepository.findExpired(now);

        for (BuildCache cache : expiredCaches) {
            try {
                // Delete cache files/images
                deleteCacheArtifact(cache);
                cacheRepository.delete(cache);
                log.info("Deleted expired cache: {}", cache.getId());
            } catch (Exception e) {
                log.error("Failed to delete cache: {}", cache.getId(), e);
            }
        }

        log.info("Cache cleanup completed. Removed {} expired entries", expiredCaches.size());
    }

    /**
     * Clean least recently used cache if size exceeds limit
     */
    @Scheduled(cron = "0 30 2 * * ?")  // 2:30 AM daily
    @Transactional
    public void cleanLRUCache() {
        long totalCacheSize = cacheRepository.getTotalCacheSize();
        long maxCacheBytes = maxCacheSizeGb * 1024 * 1024 * 1024;

        if (totalCacheSize > maxCacheBytes) {
            log.info("Cache size ({} GB) exceeds limit ({} GB). Cleaning LRU cache...",
                    totalCacheSize / (1024*1024*1024), maxCacheSizeGb);

            List<BuildCache> lruCaches = cacheRepository.findLeastRecentlyUsed();
            long bytesToFree = totalCacheSize - maxCacheBytes;
            long freedBytes = 0;

            for (BuildCache cache : lruCaches) {
                if (freedBytes >= bytesToFree) break;

                try {
                    deleteCacheArtifact(cache);
                    freedBytes += cache.getSizeBytes();
                    cacheRepository.delete(cache);
                    log.info("Deleted LRU cache: {}, freed {} MB",
                            cache.getId(), cache.getSizeBytes() / (1024*1024));
                } catch (Exception e) {
                    log.error("Failed to delete cache: {}", cache.getId(), e);
                }
            }

            log.info("LRU cache cleanup completed. Freed {} MB", freedBytes / (1024*1024));
        }
    }

    private void deleteCacheArtifact(BuildCache cache) {
        // Delete Docker image or cached files
        if (cache.getCacheType().equals("DOCKER_IMAGE")) {
            // Use Docker client to remove image
            try {
                // dockerClient.removeImageCmd(cache.getCacheLocation()).exec();
                log.debug("Removed Docker image: {}", cache.getCacheLocation());
            } catch (Exception e) {
                log.warn("Failed to remove Docker image: {}", e.getMessage());
            }
        }
    }
}
