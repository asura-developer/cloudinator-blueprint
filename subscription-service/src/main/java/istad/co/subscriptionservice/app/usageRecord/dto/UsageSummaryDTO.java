package istad.co.subscriptionservice.app.usageRecord.dto;

import istad.co.subscriptionservice.domain.status.UsageType;
import lombok.*;
import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageSummaryDTO {
    private Long subscriptionId;
    private Map<UsageType, BigDecimal> usageByType;
    private Map<UsageType, BigDecimal> quotaByType;
    private Map<UsageType, BigDecimal> remainingByType;
    private Map<UsageType, Double> usagePercentage;
}