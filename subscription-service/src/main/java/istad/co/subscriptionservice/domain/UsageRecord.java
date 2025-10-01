package istad.co.subscriptionservice.domain;

import istad.co.subscriptionservice.domain.status.UsageType;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "usage_records", indexes = {
        @Index(name = "idx_usage_records_subscription", columnList = "subscription_id"),
        @Index(name = "idx_usage_records_date", columnList = "usage_date"),
        @Index(name = "idx_usage_records_type", columnList = "usage_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;

    @Enumerated(EnumType.STRING)
    @Column(name = "usage_type", nullable = false)
    private UsageType usageType;

    @Column(name = "usage_amount", nullable = false)
    private BigDecimal usageAmount;

    @Column(nullable = false)
    private String unit;

    @Column(name = "usage_date", nullable = false)
    private LocalDate usageDate;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

