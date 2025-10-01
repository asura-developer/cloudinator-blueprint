package istad.co.subscriptionservice.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "plans", indexes = {
        @Index(name = "idx_plans_name", columnList = "name"),
        @Index(name = "idx_plans_active", columnList = "is_active")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "monthly_price")
    private BigDecimal monthlyPrice;

    @Column(name = "yearly_price")
    private BigDecimal yearlyPrice;

    @Column(name = "max_projects")
    private Integer maxProjects;

    @Column(name = "max_deployments_per_month")
    private Integer maxDeploymentsPerMonth;

    @Column(name = "max_build_minutes_per_month")
    private Integer maxBuildMinutesPerMonth;

    @Column(name = "max_bandwidth_gb_per_month")
    private Integer maxBandwidthGbPerMonth;

    @Column(name = "max_storage_gb")
    private Integer maxStorageGb;

    @Column(name = "max_databases")
    private Integer maxDatabases;

    @Column(name = "max_team_members")
    private Integer maxTeamMembers;

    @Column(name = "custom_domains_included")
    private Integer customDomainsIncluded;

    @Column(name = "ssl_certificates_included")
    private Boolean sslCertificatesIncluded;

    @Column(name = "priority_support")
    private Boolean prioritySupport;

    @Column(name = "is_active")
    private Boolean isActive = true;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

