package istad.co.subscriptionservice.app.subscription.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpgradeSubscriptionRequest {
    @NotNull(message = "Plan ID is required")
    private Long newPlanId;
}