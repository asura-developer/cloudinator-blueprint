package istad.co.deliveryservice.app.build.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBuildConfigRequest {
    private Boolean cacheEnabled;
    private Boolean parallelBuilds;
    private String dockerfilePath;
    private String targetStage;
    private Boolean compressLayers;
    private String preBuildScript;
    private String postBuildScript;
}
