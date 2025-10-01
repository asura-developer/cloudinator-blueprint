package istad.co.projectservice.app.enviroment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEnvironmentRequest {
    @NotBlank(message = "Environment name is required")
    private String name;

    private String description;

    @NotBlank(message = "Branch pattern is required")
    private String branchPattern;

    private Boolean isProduction = false;

    private Boolean autoDeploy = true;
}

