package istad.co.deliveryservice.domain;

import istad.co.deliveryservice.domain.status.HookTrigger;
import istad.co.deliveryservice.domain.status.HookType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "deployment_hooks", indexes = {
        @Index(name = "idx_hook_project", columnList = "project_id"),
        @Index(name = "idx_hook_enabled", columnList = "enabled")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeploymentHook {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HookType hookType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HookTrigger trigger;

    @Column(name = "script", columnDefinition = "TEXT")
    private String script;

    @Column(name = "webhook_url")
    private String webhookUrl;

    @Column(name = "timeout_seconds")
    private Integer timeoutSeconds = 300;

    @Column(name = "retry_on_failure")
    private Boolean retryOnFailure = false;

    @Column(name = "enabled")
    private Boolean enabled = true;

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