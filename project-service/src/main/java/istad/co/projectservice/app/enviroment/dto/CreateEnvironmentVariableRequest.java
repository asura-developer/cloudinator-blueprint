package istad.co.projectservice.app.enviroment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEnvironmentVariableRequest {
    @NotBlank(message = "Key is required")
    private String key;

    @NotBlank(message = "Value is required")
    private String value;

    private Long environmentId; // null = all environments

    private Boolean encrypt = false;
}

