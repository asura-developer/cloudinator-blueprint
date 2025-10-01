package istad.co.deliveryservice.app.deploy.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentLogsDTO {
    private Long deploymentId;
    private String logs;
    private Boolean isComplete;
}