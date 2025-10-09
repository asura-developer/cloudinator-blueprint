package istad.co.deliveryservice.domain;

import istad.co.deliveryservice.domain.status.SplitType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "traffic_splits", indexes = {
        @Index(name = "idx_traffic_project", columnList = "project_id"),
        @Index(name = "idx_traffic_active", columnList = "is_active")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrafficSplit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "environment_id", nullable = false)
    private Long environmentId;

    @Column(name = "current_deployment_id")
    private Long currentDeploymentId;

    @Column(name = "target_deployment_id")
    private Long targetDeploymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SplitType splitType; // CANARY, BLUE_GREEN

    @Column(name = "current_percentage")
    private Integer currentPercentage = 100;

    @Column(name = "target_percentage")
    private Integer targetPercentage = 0;

    @Column(name = "is_active")
    private Boolean isActive = true;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "next_increment_at")
    private LocalDateTime nextIncrementAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        startedAt = LocalDateTime.now();
    }
}
