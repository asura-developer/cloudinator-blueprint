package istad.co.deliveryservice.app.client.project.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectInfo {
    private Long id;
    private String name;
    private String repositoryUrl;
    private String defaultBranch;
    private String framework;
    private String buildCommand;
    private String outputDirectory;
}
