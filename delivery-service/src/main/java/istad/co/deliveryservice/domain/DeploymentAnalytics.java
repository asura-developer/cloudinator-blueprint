package istad.co.deliveryservice.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "deployment_analytics", indexes = {
        @Index(name = "idx_analytics_deployment", columnList = "deployment_id"),
        @Index(name = "idx_analytics_timestamp", columnList = "timestamp")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeploymentAnalytics {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deployment_id", nullable = false)
    private Long deploymentId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "build_duration_seconds")
    private Long buildDurationSeconds;

    @Column(name = "build_cache_hit")
    private Boolean buildCacheHit;

    @Column(name = "docker_image_size_mb")
    private Long dockerImageSizeMb;

    // Deployment metrics
    @Column(name = "deploy_duration_seconds")
    private Long deployDurationSeconds;

    @Column(name = "total_duration_seconds")
    private Long totalDurationSeconds;

    // Resource usage
    @Column(name = "cpu_usage_percent")
    private Double cpuUsagePercent;

    @Column(name = "memory_usage_mb")
    private Long memoryUsageMb;

    // Performance metrics (post-deployment)
    @Column(name = "avg_response_time_ms")
    private Integer avgResponseTimeMs;

    @Column(name = "error_rate_percent")
    private Double errorRatePercent;

    @Column(name = "success_rate_percent")
    private Double successRatePercent;

    // Health metrics
    @Column(name = "health_check_failures")
    private Integer healthCheckFailures;

    @Column(name = "restart_count")
    private Integer restartCount;

    // Cost estimation
    @Column(name = "estimated_cost_usd")
    private BigDecimal estimatedCostUsd;

    @Column(name = "timestamp")
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        timestamp = LocalDateTime.now();
    }
}
