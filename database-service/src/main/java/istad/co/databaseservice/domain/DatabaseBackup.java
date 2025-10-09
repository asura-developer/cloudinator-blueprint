package istad.co.databaseservice.domain;

import istad.co.databaseservice.domain.status.BackupStatus;
import istad.co.databaseservice.domain.status.BackupType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "database_backups", indexes = {
        @Index(name = "idx_db_backups_instance", columnList = "database_instance_id"),
        @Index(name = "idx_db_backups_created", columnList = "created_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseBackup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "database_instance_id", nullable = false)
    private DatabaseInstance databaseInstance;

    @Column(name = "backup_name", nullable = false)
    private String backupName;

    @Enumerated(EnumType.STRING)
    private BackupType backupType;

    @Enumerated(EnumType.STRING)
    private BackupStatus status;

    @Column(name = "file_path")
    private String filePath;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "nexus_url")
    private String nexusUrl;

    @Column(name = "backup_started_at")
    private LocalDateTime backupStartedAt;

    @Column(name = "backup_completed_at")
    private LocalDateTime backupCompletedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }


}
