package istad.co.deliveryservice.app.stategyDeployment.dto;

import istad.co.deliveryservice.domain.status.HookTrigger;
import istad.co.deliveryservice.domain.status.HookType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateHookRequest {
    @NotNull
    private Long projectId;

    @NotNull
    private String name;

    @NotNull
    private HookType hookType;

    @NotNull
    private HookTrigger trigger;

    private String script;
    private String webhookUrl;
    private Integer timeoutSeconds = 300;
    private Boolean retryOnFailure = false;
    private Boolean enabled = true;
}

