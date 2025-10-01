package istad.co.projectservice.app.project.dto;

import istad.co.projectservice.domain.status.ProjectFramework;
import istad.co.projectservice.domain.status.ProjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProjectRequest {

    @NotBlank(message = "Project name is required")
    private String name;

    private String description;

    @NotNull(message = "User ID is required")
    private Long userId;

    private Long teamId;

    @NotNull(message = "Project type is required")
    private ProjectType type;

    private ProjectFramework framework;

    @NotBlank(message = "Repository URL is required")
    private String repositoryUrl;

    private String repositoryProvider = "GITHUB";

    private String defaultBranch = "main";

    private String buildCommand;

    private String outputDirectory;

    private String installCommand;

    private String rootDirectory;

    private String nodeVersion;

    private String javaVersion;

    private Boolean autoDeploy = true;
}

