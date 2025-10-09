package istad.co.deliveryservice.app.preview.dto;

import istad.co.deliveryservice.domain.status.PreviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PreviewDeploymentDTO {
    private Long id;
    private Long projectId;
    private Long deploymentId;
    private Integer pullRequestNumber;
    private String branchName;
    private String previewUrl;
    private PreviewStatus status;
    private LocalDateTime expiresAt;
    private Boolean isProtected;
    private Long createdBy;
    private LocalDateTime createdAt;
}
