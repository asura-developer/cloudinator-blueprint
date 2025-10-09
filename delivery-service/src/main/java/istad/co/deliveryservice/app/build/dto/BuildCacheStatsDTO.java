package istad.co.deliveryservice.app.build.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BuildCacheStatsDTO {
    private Long totalCacheEntries;
    private Long totalCacheSizeBytes;
    private Long totalCacheSizeMB;
    private Long oldestCacheAge;
    private Long cacheHitRate;
    private LocalDateTime lastCleanup;
}
