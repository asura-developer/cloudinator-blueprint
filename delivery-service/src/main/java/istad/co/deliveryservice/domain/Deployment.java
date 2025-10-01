package istad.co.deliveryservice.domain;

import istad.co.deliveryservice.domain.status.DeploymentStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "deployments", indexes = {
        @Index(name = "idx_deployments_project", columnList = "project_id"),
        @Index(name = "idx_deployments_status", columnList = "status"),
        @Index(name = "idx_deployments_created", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Deployment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deployment_number", nullable = false, unique = true)
    private String deploymentNumber;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "environment_id", nullable = false)
    private Long environmentId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeploymentStatus status;

    // Git information
    @Column(name = "repository_url")
    private String repositoryUrl;

    @Column(name = "commit_sha")
    private String commitSha;

    @Column(name = "branch")
    private String branch;

    // Project configuration
    @Column(name = "project_type")
    private String projectType; // REACT, SPRING_BOOT, etc.

    @Column(name = "build_command")
    private String buildCommand;

    @Column(name = "output_directory")
    private String outputDirectory;

    // Deployment details
    @Column(name = "docker_image")
    private String dockerImage;

    @Column(name = "deployment_url")
    private String deploymentUrl;

    @Column(name = "nexus_artifact_url")
    private String nexusArtifactUrl;

    // Timing
    @Column(name = "build_start_time")
    private LocalDateTime buildStartTime;

    @Column(name = "build_end_time")
    private LocalDateTime buildEndTime;

    @Column(name = "deploy_start_time")
    private LocalDateTime deployStartTime;

    @Column(name = "deploy_end_time")
    private LocalDateTime deployEndTime;

    // Error handling
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "build_logs_url")
    private String buildLogsUrl;

    // Flags
    @Column(name = "is_production")
    private Boolean isProduction = false;

    @Column(name = "is_rollback")
    private Boolean isRollback = false;

    @Column(name = "previous_deployment_id")
    private Long previousDeploymentId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "deployment", cascade = CascadeType.ALL)
    @Builder.Default
    private List<DeploymentStep> deploymentSteps = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (deploymentNumber == null) {
            deploymentNumber = "DEP-" + System.currentTimeMillis();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

}

