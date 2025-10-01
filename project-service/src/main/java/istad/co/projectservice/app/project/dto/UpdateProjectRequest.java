package istad.co.projectservice.app.project.dto;

import istad.co.projectservice.domain.status.ProjectFramework;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProjectRequest {
    private String name;
    private String description;
    private ProjectFramework framework;
    private String buildCommand;
    private String outputDirectory;
    private String installCommand;
    private String rootDirectory;
    private String nodeVersion;
    private String javaVersion;
    private Boolean autoDeploy;
}

