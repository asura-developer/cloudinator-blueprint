package istad.co.projectservice.app.enviroment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddDomainRequest {
    @NotBlank(message = "Domain is required")
    private String domain;

    private Long environmentId;

    private Boolean enableSsl = true;
}

