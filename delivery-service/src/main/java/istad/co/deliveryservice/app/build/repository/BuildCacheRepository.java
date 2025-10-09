package istad.co.deliveryservice.app.build.repository;

import istad.co.deliveryservice.domain.BuildCache;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BuildCacheRepository extends JpaRepository<BuildCache, Long> {

    @Query("SELECT bc FROM BuildCache bc WHERE bc.projectId = :projectId " +
            "AND bc.cacheHash = :cacheHash AND bc.expiresAt > :now")
    Optional<BuildCache> findValidCache(@Param("projectId") Long projectId,
                                        @Param("cacheHash") String cacheHash,
                                        @Param("now") LocalDateTime now);

    @Query("SELECT bc FROM BuildCache bc WHERE bc.expiresAt < :now")
    List<BuildCache> findExpired(@Param("now") LocalDateTime now);

    @Query("SELECT SUM(bc.sizeBytes) FROM BuildCache bc")
    Long getTotalCacheSize();

    @Query("SELECT bc FROM BuildCache bc ORDER BY bc.lastUsed ASC")
    List<BuildCache> findLeastRecentlyUsed();

    List<BuildCache> findByProjectId(Long projectId);
}
