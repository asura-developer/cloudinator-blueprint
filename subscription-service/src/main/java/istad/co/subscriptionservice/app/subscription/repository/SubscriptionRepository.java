package istad.co.subscriptionservice.app.subscription.repository;

import istad.co.subscriptionservice.domain.Subscription;
import istad.co.subscriptionservice.domain.status.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    Optional<Subscription> findByUserId(Long userId);
    List<Subscription> findByStatusAndCurrentPeriodEndBefore(
            SubscriptionStatus status,
            LocalDateTime date
    );
    Long countByPlanIdAndStatus(Long planId, SubscriptionStatus status);
}
