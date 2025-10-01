package istad.co.subscriptionservice.app.subscription.dto;

import istad.co.subscriptionservice.app.plan.dto.PlanDTO;
import istad.co.subscriptionservice.domain.status.BillingCycle;
import istad.co.subscriptionservice.domain.status.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionDTO {
    private Long id;
    private Long userId;
    private PlanDTO plan;
    private SubscriptionStatus status;
    private BillingCycle billingCycle;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private Boolean cancelAtPeriodEnd;
    private LocalDateTime trialStart;
    private LocalDateTime trialEnd;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

