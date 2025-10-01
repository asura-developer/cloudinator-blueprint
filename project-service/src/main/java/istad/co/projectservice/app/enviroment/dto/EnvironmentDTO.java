package istad.co.projectservice.app.enviroment.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentDTO {
    private Long id;
    private String name;
    private String description;
    private String branchPattern;
    private String url;
    private Boolean isProduction;
    private Boolean autoDeploy;
    private LocalDateTime createdAt;
}

