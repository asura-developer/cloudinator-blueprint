package istad.co.subscriptionservice.app.subscription.service;


import istad.co.subscriptionservice.app.plan.dto.PlanDTO;
import istad.co.subscriptionservice.app.subscription.dto.CreateSubscriptionRequest;
import istad.co.subscriptionservice.app.subscription.dto.SubscriptionDTO;
import istad.co.subscriptionservice.app.subscription.dto.UpgradeSubscriptionRequest;
import istad.co.subscriptionservice.app.usageRecord.dto.UsageSummaryDTO;
import istad.co.subscriptionservice.domain.status.UsageType;

import java.math.BigDecimal;
import java.util.List;

public interface SubscriptionService {

    SubscriptionDTO createSubscription(CreateSubscriptionRequest request);

    SubscriptionDTO getSubscriptionByUserId(Long userId);

    SubscriptionDTO upgradeSubscription(Long subscriptionId, UpgradeSubscriptionRequest request);

    void cancelSubscription(Long subscriptionId, Boolean immediately);

    void recordUsage(Long subscriptionId, UsageType usageType, BigDecimal amount, Long projectId);

    UsageSummaryDTO getUsageSummary(Long subscriptionId);

    List<PlanDTO> getAllActivePlans();


}

