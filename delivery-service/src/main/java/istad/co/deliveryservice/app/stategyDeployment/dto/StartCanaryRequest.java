package istad.co.deliveryservice.app.stategyDeployment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StartCanaryRequest {
    @NotNull
    private Long projectId;

    @NotNull
    private Long environmentId;

    @NotNull
    private String dockerImage;

    private Integer initialPercentage;
}
