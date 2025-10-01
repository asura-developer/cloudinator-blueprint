package istad.co.subscriptionservice.app.plan.dto;

import lombok.*;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanDTO {
    private Long id;
    private String name;
    private String description;
    private BigDecimal monthlyPrice;
    private BigDecimal yearlyPrice;
    private Integer maxProjects;
    private Integer maxDeploymentsPerMonth;
    private Integer maxBuildMinutesPerMonth;
    private Integer maxBandwidthGbPerMonth;
    private Integer maxStorageGb;
    private Integer maxDatabases;
    private Integer maxTeamMembers;
    private Integer customDomainsIncluded;
    private Boolean sslCertificatesIncluded;
    private Boolean prioritySupport;
}

