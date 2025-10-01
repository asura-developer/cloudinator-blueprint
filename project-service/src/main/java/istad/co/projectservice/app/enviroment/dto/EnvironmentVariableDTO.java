package istad.co.projectservice.app.enviroment.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentVariableDTO {
    private Long id;
    private String key;
    private String value;
    private Long environmentId;
    private String environmentName;
    private Boolean isEncrypted;
    private Boolean isSystem;
}
