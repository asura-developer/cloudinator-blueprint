package istad.co.subscriptionservice.app.subscription.service;

import istad.co.subscriptionservice.app.event.SubscriptionEvent;
import istad.co.subscriptionservice.app.plan.dto.PlanDTO;
import istad.co.subscriptionservice.app.plan.repository.PlanRepository;
import istad.co.subscriptionservice.app.subscription.dto.CreateSubscriptionRequest;
import istad.co.subscriptionservice.app.subscription.dto.SubscriptionDTO;
import istad.co.subscriptionservice.app.subscription.dto.UpgradeSubscriptionRequest;
import istad.co.subscriptionservice.app.subscription.repository.SubscriptionRepository;
import istad.co.subscriptionservice.app.usageRecord.dto.UsageSummaryDTO;
import istad.co.subscriptionservice.app.usageRecord.repository.UsageRecordRepository;
import istad.co.subscriptionservice.domain.Plan;
import istad.co.subscriptionservice.domain.Subscription;
import istad.co.subscriptionservice.domain.UsageRecord;
import istad.co.subscriptionservice.domain.status.BillingCycle;
import istad.co.subscriptionservice.domain.status.SubscriptionStatus;
import istad.co.subscriptionservice.domain.status.UsageType;
import istad.co.subscriptionservice.exception.QuotaExceededException;
import istad.co.subscriptionservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionServiceImpl implements SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final UsageRecordRepository usageRecordRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String SUBSCRIPTION_EVENTS_TOPIC = "subscription-events";

    @Override
    @Transactional
    public SubscriptionDTO createSubscription(CreateSubscriptionRequest request) {
        log.info("Creating subscription for user: {}", request.getUserId());

        // Check if user already has subscription
        Optional<Subscription> existing = subscriptionRepository.findByUserId(request.getUserId());
        if (existing.isPresent()) {
            throw new IllegalStateException("User already has an active subscription");
        }

        Plan plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found"));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime periodEnd = request.getBillingCycle().equals(BillingCycle.MONTHLY)
                ? now.plusMonths(1)
                : now.plusYears(1);

        Subscription subscription = Subscription.builder()
                .userId(request.getUserId())
                .plan(plan)
                .status(request.getStartTrial() ? SubscriptionStatus.TRIAL : SubscriptionStatus.ACTIVE)
                .billingCycle(request.getBillingCycle())
                .currentPeriodStart(now)
                .currentPeriodEnd(periodEnd)
                .cancelAtPeriodEnd(false)
                .build();

        if (request.getStartTrial()) {
            subscription.setTrialStart(now);
            subscription.setTrialEnd(now.plusDays(14)); // 14-day trial
        }

        subscription = subscriptionRepository.save(subscription);

        // Publish event
        publishSubscriptionEvent("subscription.created", subscription);

        log.info("Subscription created successfully: {}", subscription.getId());
        return mapToDTO(subscription);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionDTO getSubscriptionByUserId(Long userId) {
        Subscription subscription = subscriptionRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found for user"));
        return mapToDTO(subscription);
    }

    @Override
    @Transactional
    public SubscriptionDTO upgradeSubscription(Long subscriptionId, UpgradeSubscriptionRequest request) {
        log.info("Upgrading subscription: {}", subscriptionId);

        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        Plan newPlan = planRepository.findById(request.getNewPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found"));

        Plan oldPlan = subscription.getPlan();
        subscription.setPlan(newPlan);
        subscription = subscriptionRepository.save(subscription);

        // Publish event
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("oldPlanId", oldPlan.getId());
        metadata.put("newPlanId", newPlan.getId());
        publishSubscriptionEvent("subscription.upgraded", subscription, metadata);

        log.info("Subscription upgraded successfully: {}", subscriptionId);
        return mapToDTO(subscription);
    }

    @Override
    @Transactional
    public void cancelSubscription(Long subscriptionId, Boolean immediately) {
        log.info("Cancelling subscription: {}", subscriptionId);

        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        if (immediately) {
            subscription.setStatus(SubscriptionStatus.CANCELLED);
        } else {
            subscription.setCancelAtPeriodEnd(true);
        }

        subscriptionRepository.save(subscription);

        // Publish event
        publishSubscriptionEvent("subscription.cancelled", subscription);

        log.info("Subscription cancelled: {}", subscriptionId);
    }

    @Override
    @Transactional
    public void recordUsage(Long subscriptionId, UsageType usageType, BigDecimal amount, Long projectId) {
        log.debug("Recording usage for subscription: {}, type: {}, amount: {}",
                subscriptionId, usageType, amount);

        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        // Check quota
        checkQuota(subscription, usageType, amount);

        UsageRecord usageRecord = UsageRecord.builder()
                .subscription(subscription)
                .usageType(usageType)
                .usageAmount(amount)
                .unit(getUnitForUsageType(usageType))
                .usageDate(LocalDate.now())
                .projectId(projectId)
                .build();

        usageRecordRepository.save(usageRecord);
    }

    @Override
    @Transactional(readOnly = true)
    public UsageSummaryDTO getUsageSummary(Long subscriptionId) {
        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        LocalDate periodStart = subscription.getCurrentPeriodStart().toLocalDate();
        LocalDate periodEnd = subscription.getCurrentPeriodEnd().toLocalDate();

        Map<UsageType, BigDecimal> usageByType = new HashMap<>();
        Map<UsageType, BigDecimal> quotaByType = new HashMap<>();
        Map<UsageType, BigDecimal> remainingByType = new HashMap<>();
        Map<UsageType, Double> usagePercentage = new HashMap<>();

        for (UsageType type : UsageType.values()) {
            BigDecimal usage = usageRecordRepository.sumUsageByTypeAndDateRange(
                    subscriptionId, type, periodStart, periodEnd
            );
            usage = usage != null ? usage : BigDecimal.ZERO;

            BigDecimal quota = getQuotaForUsageType(subscription.getPlan(), type);
            BigDecimal remaining = quota.subtract(usage);
            Double percentage = quota.compareTo(BigDecimal.ZERO) > 0
                    ? usage.divide(quota, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue()
                    : 0.0;

            usageByType.put(type, usage);
            quotaByType.put(type, quota);
            remainingByType.put(type, remaining);
            usagePercentage.put(type, percentage);
        }

        return UsageSummaryDTO.builder()
                .subscriptionId(subscriptionId)
                .usageByType(usageByType)
                .quotaByType(quotaByType)
                .remainingByType(remainingByType)
                .usagePercentage(usagePercentage)
                .build();
    }

    @Override
    public List<PlanDTO> getAllActivePlans() {
        return planRepository.findByIsActiveTrue().stream()
                .map(this::mapPlanToDTO)
                .toList();
    }

    private void checkQuota(Subscription subscription, UsageType usageType, BigDecimal newUsage) {
        LocalDate periodStart = subscription.getCurrentPeriodStart().toLocalDate();
        LocalDate periodEnd = subscription.getCurrentPeriodEnd().toLocalDate();

        BigDecimal currentUsage = usageRecordRepository.sumUsageByTypeAndDateRange(
                subscription.getId(), usageType, periodStart, periodEnd
        );
        currentUsage = currentUsage != null ? currentUsage : BigDecimal.ZERO;

        BigDecimal quota = getQuotaForUsageType(subscription.getPlan(), usageType);
        BigDecimal totalUsage = currentUsage.add(newUsage);

        if (totalUsage.compareTo(quota) > 0) {
            publishQuotaExceededEvent(subscription, usageType, quota, totalUsage);
            throw new QuotaExceededException(
                    String.format("Quota exceeded for %s. Quota: %s, Current: %s, Requested: %s",
                            usageType, quota, currentUsage, newUsage)
            );
        }
    }

    private BigDecimal getQuotaForUsageType(Plan plan, UsageType usageType) {
        return switch (usageType) {
            case BUILD_MINUTES -> BigDecimal.valueOf(plan.getMaxBuildMinutesPerMonth());
            case BANDWIDTH -> BigDecimal.valueOf(plan.getMaxBandwidthGbPerMonth());
            case STORAGE -> BigDecimal.valueOf(plan.getMaxStorageGb());
            case DEPLOYMENTS -> BigDecimal.valueOf(plan.getMaxDeploymentsPerMonth());
            case DATABASE_CONNECTIONS -> BigDecimal.valueOf(plan.getMaxDatabases() * 100);
        };
    }

    private String getUnitForUsageType(UsageType usageType) {
        return switch (usageType) {
            case BUILD_MINUTES -> "minutes";
            case BANDWIDTH, STORAGE -> "GB";
            case DEPLOYMENTS -> "count";
            case DATABASE_CONNECTIONS -> "connections";
        };
    }

    private void publishSubscriptionEvent(String eventType, Subscription subscription) {
        publishSubscriptionEvent(eventType, subscription, new HashMap<>());
    }

    private void publishSubscriptionEvent(String eventType, Subscription subscription, Map<String, Object> metadata) {
        SubscriptionEvent event = SubscriptionEvent.builder()
                .eventType(eventType)
                .subscriptionId(subscription.getId())
                .userId(subscription.getUserId())
                .planId(subscription.getPlan().getId())
                .status(subscription.getStatus().toString())
                .metadata(metadata)
                .timestamp(LocalDateTime.now())
                .build();

        kafkaTemplate.send(SUBSCRIPTION_EVENTS_TOPIC, event);
        log.info("Published event: {} for subscription: {}", eventType, subscription.getId());
    }

    private void publishQuotaExceededEvent(Subscription subscription, UsageType usageType,
                                           BigDecimal quota, BigDecimal usage) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("usageType", usageType.toString());
        metadata.put("quota", quota);
        metadata.put("usage", usage);

        publishSubscriptionEvent("quota.exceeded", subscription, metadata);
    }

    private SubscriptionDTO mapToDTO(Subscription subscription) {
        return SubscriptionDTO.builder()
                .id(subscription.getId())
                .userId(subscription.getUserId())
                .plan(mapPlanToDTO(subscription.getPlan()))
                .status(subscription.getStatus())
                .billingCycle(subscription.getBillingCycle())
                .currentPeriodStart(subscription.getCurrentPeriodStart())
                .currentPeriodEnd(subscription.getCurrentPeriodEnd())
                .cancelAtPeriodEnd(subscription.getCancelAtPeriodEnd())
                .trialStart(subscription.getTrialStart())
                .trialEnd(subscription.getTrialEnd())
                .createdAt(subscription.getCreatedAt())
                .updatedAt(subscription.getUpdatedAt())
                .build();
    }

    private PlanDTO mapPlanToDTO(Plan plan) {
        return PlanDTO.builder()
                .id(plan.getId())
                .name(plan.getName())
                .description(plan.getDescription())
                .monthlyPrice(plan.getMonthlyPrice())
                .yearlyPrice(plan.getYearlyPrice())
                .maxProjects(plan.getMaxProjects())
                .maxDeploymentsPerMonth(plan.getMaxDeploymentsPerMonth())
                .maxBuildMinutesPerMonth(plan.getMaxBuildMinutesPerMonth())
                .maxBandwidthGbPerMonth(plan.getMaxBandwidthGbPerMonth())
                .maxStorageGb(plan.getMaxStorageGb())
                .maxDatabases(plan.getMaxDatabases())
                .maxTeamMembers(plan.getMaxTeamMembers())
                .customDomainsIncluded(plan.getCustomDomainsIncluded())
                .sslCertificatesIncluded(plan.getSslCertificatesIncluded())
                .prioritySupport(plan.getPrioritySupport())
                .build();
    }
}
