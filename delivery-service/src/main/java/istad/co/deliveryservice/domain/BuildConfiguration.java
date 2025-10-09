package istad.co.deliveryservice.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "build_configurations", indexes = {
        @Index(name = "idx_build_config_project", columnList = "project_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BuildConfiguration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    // Build settings
    @Column(name = "cache_enabled")
    private Boolean cacheEnabled = true;

    @Column(name = "parallel_builds")
    private Boolean parallelBuilds = false;

    @Column(name = "build_args", columnDefinition = "TEXT")
    private String buildArgs;  // JSON format

    @Column(name = "environment_variables", columnDefinition = "TEXT")
    private String environmentVariables;  // JSON format

    // Docker settings
    @Column(name = "dockerfile_path")
    private String dockerfilePath = "Dockerfile";

    @Column(name = "docker_context")
    private String dockerContext = ".";

    @Column(name = "target_stage")
    private String targetStage;  // For multi-stage builds

    // Optimization settings
    @Column(name = "compress_layers")
    private Boolean compressLayers = true;

    @Column(name = "remove_cache_after_build")
    private Boolean removeCacheAfterBuild = false;

    @Column(name = "use_buildkit")
    private Boolean useBuildkit = true;

    // Custom build hooks
    @Column(name = "pre_build_script")
    private String preBuildScript;

    @Column(name = "post_build_script")
    private String postBuildScript;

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

