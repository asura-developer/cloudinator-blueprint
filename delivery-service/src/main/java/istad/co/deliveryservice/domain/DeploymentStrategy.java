package istad.co.deliveryservice.domain;

import istad.co.deliveryservice.domain.status.StrategyType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "deployment_strategies", indexes = {
        @Index(name = "idx_strategy_project", columnList = "project_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeploymentStrategy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "environment_id", nullable = false)
    private Long environmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StrategyType strategyType;

    @Column(name = "is_default")
    private Boolean isDefault = false;

    @Column(name = "blue_green_switch_mode")
    private String blueGreenSwitchMode;

    @Column(name = "canary_percentage")
    private Integer canaryPercentage;

    @Column(name = "canary_increment")
    private Integer canaryIncrement;

    @Column(name = "canary_duration_minutes")
    private Integer canaryDurationMinutes;

    @Column(name = "auto_promote")
    private Boolean autoPromote = false;

    @Column(name = "auto_rollback")
    private Boolean autoRollback = true;

    @Column(name = "health_check_path")
    private String healthCheckPath = "/actuator/health";

    @Column(name = "success_threshold")
    private Integer successThreshold = 3;

    @Column(name = "failure_threshold")
    private Integer failureThreshold = 2;

    // Monitoring
    @Column(name = "error_rate_threshold")
    private Double errorRateThreshold = 5.0;

    @Column(name = "response_time_threshold_ms")
    private Integer responseTimeThresholdMs = 1000;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

}
