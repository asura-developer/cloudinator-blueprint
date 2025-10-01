package istad.co.subscriptionservice.app.subscription.service;


import istad.co.subscriptionservice.app.plan.repository.PlanRepository;
import istad.co.subscriptionservice.app.subscription.dto.CreateSubscriptionRequest;
import istad.co.subscriptionservice.app.subscription.dto.SubscriptionDTO;
import istad.co.subscriptionservice.app.subscription.dto.UpgradeSubscriptionRequest;
import istad.co.subscriptionservice.app.subscription.repository.SubscriptionRepository;
import istad.co.subscriptionservice.app.usageRecord.repository.UsageRecordRepository;
import istad.co.subscriptionservice.domain.Plan;
import istad.co.subscriptionservice.domain.Subscription;
import istad.co.subscriptionservice.domain.status.BillingCycle;
import istad.co.subscriptionservice.domain.status.SubscriptionStatus;
import istad.co.subscriptionservice.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private PlanRepository planRepository;

    @Mock
    private UsageRecordRepository usageRecordRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private SubscriptionService subscriptionService;

    private Plan testPlan;
    private Subscription testSubscription;

    @BeforeEach
    void setUp() {
        testPlan = Plan.builder()
                .id(1L)
                .name("Pro")
                .monthlyPrice(BigDecimal.valueOf(29.00))
                .maxProjects(10)
                .maxDeploymentsPerMonth(1000)
                .maxBuildMinutesPerMonth(3000)
                .maxBandwidthGbPerMonth(500)
                .maxStorageGb(50)
                .maxDatabases(5)
                .build();

        testSubscription = Subscription.builder()
                .id(1L)
                .userId(100L)
                .plan(testPlan)
                .status(SubscriptionStatus.ACTIVE)
                .billingCycle(BillingCycle.MONTHLY)
                .currentPeriodStart(LocalDateTime.now())
                .currentPeriodEnd(LocalDateTime.now().plusMonths(1))
                .build();
    }

    @Test
    void createSubscription_Success() {
        // Arrange
        CreateSubscriptionRequest request = CreateSubscriptionRequest.builder()
                .userId(100L)
                .planId(1L)
                .billingCycle(BillingCycle.MONTHLY)
                .startTrial(false)
                .build();

        when(subscriptionRepository.findByUserId(100L)).thenReturn(Optional.empty());
        when(planRepository.findById(1L)).thenReturn(Optional.of(testPlan));
        when(subscriptionRepository.save(any(Subscription.class))).thenReturn(testSubscription);

        // Act
        SubscriptionDTO result = subscriptionService.createSubscription(request);

        // Assert
        assertNotNull(result);
        assertEquals(100L, result.getUserId());
        assertEquals(SubscriptionStatus.ACTIVE, result.getStatus());
        verify(subscriptionRepository).save(any(Subscription.class));
        verify(kafkaTemplate).send(eq("subscription-events"), any());
    }

    @Test
    void createSubscription_UserAlreadyHasSubscription_ThrowsException() {
        // Arrange
        CreateSubscriptionRequest request = CreateSubscriptionRequest.builder()
                .userId(100L)
                .planId(1L)
                .billingCycle(BillingCycle.MONTHLY)
                .build();

        when(subscriptionRepository.findByUserId(100L)).thenReturn(Optional.of(testSubscription));

        // Act & Assert
        assertThrows(IllegalStateException.class,
                () -> subscriptionService.createSubscription(request));
    }

    @Test
    void getSubscriptionByUserId_Success() {
        // Arrange
        when(subscriptionRepository.findByUserId(100L)).thenReturn(Optional.of(testSubscription));

        // Act
        SubscriptionDTO result = subscriptionService.getSubscriptionByUserId(100L);

        // Assert
        assertNotNull(result);
        assertEquals(100L, result.getUserId());
        assertEquals("Pro", result.getPlan().getName());
    }

    @Test
    void getSubscriptionByUserId_NotFound_ThrowsException() {
        // Arrange
        when(subscriptionRepository.findByUserId(100L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ResourceNotFoundException.class,
                () -> subscriptionService.getSubscriptionByUserId(100L));
    }

    @Test
    void upgradeSubscription_Success() {
        // Arrange
        Plan enterprisePlan = Plan.builder()
                .id(2L)
                .name("Enterprise")
                .monthlyPrice(BigDecimal.valueOf(99.00))
                .build();

        UpgradeSubscriptionRequest request = UpgradeSubscriptionRequest.builder()
                .newPlanId(2L)
                .build();

        when(subscriptionRepository.findById(1L)).thenReturn(Optional.of(testSubscription));
        when(planRepository.findById(2L)).thenReturn(Optional.of(enterprisePlan));
        when(subscriptionRepository.save(any(Subscription.class))).thenReturn(testSubscription);

        // Act
        SubscriptionDTO result = subscriptionService.upgradeSubscription(1L, request);

        // Assert
        assertNotNull(result);
        verify(subscriptionRepository).save(any(Subscription.class));
        verify(kafkaTemplate).send(eq("subscription-events"), any());
    }

    @Test
    void cancelSubscription_Immediately() {
        // Arrange
        when(subscriptionRepository.findById(1L)).thenReturn(Optional.of(testSubscription));

        // Act
        subscriptionService.cancelSubscription(1L, true);

        // Assert
        assertEquals(SubscriptionStatus.CANCELLED, testSubscription.getStatus());
        verify(subscriptionRepository).save(testSubscription);
    }
}