package istad.co.deliveryservice.app.stategyDeployment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentComparisonDTO {
    private String metric;
    private Object deployment1Value;
    private Object deployment2Value;
    private String unit;
    private Double percentageDifference;
}
