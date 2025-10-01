package istad.co.subscriptionservice.app.subscription.controller;


import istad.co.subscriptionservice.app.subscription.dto.CreateSubscriptionRequest;
import istad.co.subscriptionservice.app.subscription.dto.SubscriptionDTO;
import istad.co.subscriptionservice.app.subscription.dto.UpgradeSubscriptionRequest;
import istad.co.subscriptionservice.app.subscription.service.SubscriptionService;
import istad.co.subscriptionservice.app.usageRecord.dto.UsageSummaryDTO;
import istad.co.subscriptionservice.domain.status.UsageType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping
    public ResponseEntity<SubscriptionDTO> createSubscription(
            @Valid @RequestBody CreateSubscriptionRequest request) {
        SubscriptionDTO subscription = subscriptionService.createSubscription(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(subscription);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<SubscriptionDTO> getSubscriptionByUserId(@PathVariable Long userId) {
        SubscriptionDTO subscription = subscriptionService.getSubscriptionByUserId(userId);
        return ResponseEntity.ok(subscription);
    }

    @PutMapping("/{id}/upgrade")
    public ResponseEntity<SubscriptionDTO> upgradeSubscription(
            @PathVariable Long id,
            @Valid @RequestBody UpgradeSubscriptionRequest request) {
        SubscriptionDTO subscription = subscriptionService.upgradeSubscription(id, request);
        return ResponseEntity.ok(subscription);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelSubscription(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") Boolean immediately) {
        subscriptionService.cancelSubscription(id, immediately);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/usage")
    public ResponseEntity<UsageSummaryDTO> getUsageSummary(@PathVariable Long id) {
        UsageSummaryDTO usage = subscriptionService.getUsageSummary(id);
        return ResponseEntity.ok(usage);
    }

    @PostMapping("/{id}/usage")
    public ResponseEntity<Void> recordUsage(
            @PathVariable Long id,
            @RequestParam UsageType type,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) Long projectId) {
        subscriptionService.recordUsage(id, type, amount, projectId);
        return ResponseEntity.ok().build();
    }
}



