package istad.co.projectservice.domain;

import istad.co.projectservice.domain.status.ProjectFramework;
import istad.co.projectservice.domain.status.ProjectStatus;
import istad.co.projectservice.domain.status.ProjectType;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "projects", indexes = {
        @Index(name = "idx_projects_name", columnList = "name"),
        @Index(name = "idx_projects_user", columnList = "user_id"),
        @Index(name = "idx_projects_status", columnList = "status"),
        @Index(name = "idx_projects_slug", columnList = "slug", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "slug", unique = true, nullable = false)
    private String slug;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "team_id")
    private Long teamId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProjectType type;

    @Enumerated(EnumType.STRING)
    private ProjectFramework framework;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProjectStatus status;

    @Column(name = "repository_url")
    private String repositoryUrl;

    @Column(name = "repository_provider")
    private String repositoryProvider;

    @Column(name = "default_branch")
    private String defaultBranch = "main";

    @Column(name = "build_command")
    private String buildCommand;

    @Column(name = "output_directory")
    private String outputDirectory;

    @Column(name = "install_command")
    private String installCommand;

    @Column(name = "root_directory")
    private String rootDirectory;

    @Column(name = "node_version")
    private String nodeVersion;

    @Column(name = "java_version")
    private String javaVersion;

    @Column(name = "auto_deploy")
    private Boolean autoDeploy = true;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Environment> environments = new ArrayList<>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<EnvironmentVariable> environmentVariables = new ArrayList<>();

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
