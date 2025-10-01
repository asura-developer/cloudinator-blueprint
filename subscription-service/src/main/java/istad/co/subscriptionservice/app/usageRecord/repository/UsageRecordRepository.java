package istad.co.subscriptionservice.app.usageRecord.repository;

import istad.co.subscriptionservice.domain.UsageRecord;
import istad.co.subscriptionservice.domain.status.UsageType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface UsageRecordRepository extends JpaRepository<UsageRecord, Long> {

    List<UsageRecord> findBySubscriptionIdAndUsageDateBetween(
            Long subscriptionId,
            LocalDate start,
            LocalDate end
    );

    @Query("SELECT SUM(ur.usageAmount) FROM UsageRecord ur " +
            "WHERE ur.subscription.id = :subscriptionId " +
            "AND ur.usageType = :usageType " +
            "AND ur.usageDate BETWEEN :start AND :end")
    BigDecimal sumUsageByTypeAndDateRange(
            @Param("subscriptionId") Long subscriptionId,
            @Param("usageType") UsageType usageType,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end
    );
}

