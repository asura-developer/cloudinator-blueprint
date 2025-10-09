package istad.co.deliveryservice.app.stategyDeployment.dto;

import istad.co.deliveryservice.domain.status.HookTrigger;
import istad.co.deliveryservice.domain.status.HookType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentHookDTO {
    private Long id;
    private Long projectId;
    private String name;
    private HookType hookType;
    private HookTrigger trigger;
    private String script;
    private String webhookUrl;
    private Integer timeoutSeconds;
    private Boolean retryOnFailure;
    private Boolean enabled;
    private LocalDateTime createdAt;
}
