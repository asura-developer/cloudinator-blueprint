package istad.co.deliveryservice.app.deploy.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDeploymentRequest {
    @NotNull(message = "Project ID is required")
    private Long projectId;

    @NotNull(message = "Environment ID is required")
    private Long environmentId;

    @NotNull(message = "User ID is required")
    private Long userId;

    private String commitSha;

    private String branch;

    private Boolean forceRebuild = false;
}

