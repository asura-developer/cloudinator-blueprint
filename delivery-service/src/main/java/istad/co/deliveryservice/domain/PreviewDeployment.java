package istad.co.deliveryservice.domain;

import istad.co.deliveryservice.domain.status.PreviewStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "preview_deployments", indexes = {
        @Index(name = "idx_preview_project", columnList = "project_id"),
        @Index(name = "idx_preview_pr", columnList = "pull_request_number"),
        @Index(name = "idx_preview_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreviewDeployment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "deployment_id")
    private Long deploymentId;

    @Column(name = "pull_request_number")
    private Integer pullRequestNumber;

    @Column(name = "branch_name", nullable = false)
    private String branchName;

    @Column(name = "preview_url")
    private String previewUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PreviewStatus status;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "is_protected")
    private Boolean isProtected = false;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        // Default expiry: 7 days
        if (expiresAt == null) {
            expiresAt = LocalDateTime.now().plusDays(7);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

}
