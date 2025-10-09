package istad.co.databaseservice.domain;

import istad.co.databaseservice.domain.status.DatabaseStatus;
import istad.co.databaseservice.domain.status.DatabaseType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "database_instances", indexes = {
        @Index(name = "idx_db_instances_project", columnList = "project_id"),
        @Index(name = "idx_db_instances_type", columnList = "database_type"),
        @Index(name = "idx_db_instances_status", columnList = "status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseInstance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "database_type", nullable = false)
    private DatabaseType databaseType;

    @Column(name = "database_version")
    private String databaseVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DatabaseStatus status;

    @Column(name = "connection_string")
    private String connectionString;

    @Column(name = "host")
    private String host;

    @Column(name = "port")
    private Integer port;

    @Column(name = "database_name")
    private String databaseName;

    @Column(name = "username")
    private String username;

    @Column(name = "password")
    private String password;

    @Column(name = "storage_size_gb")
    private Integer storageSizeGb;

    @Column(name = "backup_enabled")
    private Boolean backupEnabled = true;

    @Column(name = "backup_retention_days")
    private Integer backupRetentionDays = 7;

    @Column(name = "namespace")
    private String namespace;

    @Column(name = "service_name")
    private String serviceName;

    @Column(name = "pvc_name")
    private String pvcName;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "databaseInstance", cascade = CascadeType.ALL)
    private List<DatabaseBackup> backups;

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
