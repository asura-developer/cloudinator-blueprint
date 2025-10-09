package istad.co.deliveryservice.app.stategyDeployment.repository;

import istad.co.deliveryservice.domain.DeploymentAnalytics;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeploymentAnalyticsRepository extends JpaRepository<DeploymentAnalytics, Long> {

    Optional<DeploymentAnalytics> findByDeploymentId(Long deploymentId);

    List<DeploymentAnalytics> findByProjectIdAndTimestampBetween(
            Long projectId, LocalDateTime start, LocalDateTime end);

    @Query("SELECT AVG(d.buildDurationSeconds) FROM DeploymentAnalytics d " +
            "WHERE d.projectId = :projectId AND d.timestamp >= :startDate")
    Double getAverageBuildTime(@Param("projectId") Long projectId,
                               @Param("startDate") LocalDateTime startDate);

    @Query("SELECT SUM(d.estimatedCostUsd) FROM DeploymentAnalytics d " +
            "WHERE d.projectId = :projectId AND d.timestamp BETWEEN :start AND :end")
    BigDecimal getTotalCost(@Param("projectId") Long projectId,
                            @Param("start") LocalDateTime start,
                            @Param("end") LocalDateTime end);
}
