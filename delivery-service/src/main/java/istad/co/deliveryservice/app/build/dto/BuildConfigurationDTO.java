package istad.co.deliveryservice.app.build.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BuildConfigurationDTO {
    private Long id;
    private Long projectId;
    private Boolean cacheEnabled;
    private Boolean parallelBuilds;
    private String dockerfilePath;
    private String dockerContext;
    private String targetStage;
    private Boolean compressLayers;
    private Boolean useBuildkit;
    private String preBuildScript;
    private String postBuildScript;
}

