package istad.co.projectservice.app.project.dto;

import istad.co.projectservice.domain.status.ProjectFramework;
import istad.co.projectservice.domain.status.ProjectStatus;
import istad.co.projectservice.domain.status.ProjectType;
import istad.co.projectservice.app.enviroment.dto.EnvironmentDTO;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectDTO {
    private Long id;
    private String name;
    private String description;
    private String slug;
    private Long userId;
    private Long teamId;
    private ProjectType type;
    private ProjectFramework framework;
    private ProjectStatus status;
    private String repositoryUrl;
    private String repositoryProvider;
    private String defaultBranch;
    private String buildCommand;
    private String outputDirectory;
    private String installCommand;
    private String rootDirectory;
    private String nodeVersion;
    private String javaVersion;
    private Boolean autoDeploy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<EnvironmentDTO> environments;
}

