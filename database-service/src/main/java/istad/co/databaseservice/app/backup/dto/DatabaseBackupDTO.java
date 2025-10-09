package istad.co.databaseservice.app.backup.dto;

import istad.co.databaseservice.domain.status.BackupStatus;
import istad.co.databaseservice.domain.status.BackupType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseBackupDTO {
    private Long id;
    private Long databaseInstanceId;
    private String backupName;
    private BackupType backupType;
    private BackupStatus status;
    private Long fileSizeBytes;
    private String nexusUrl;
    private LocalDateTime backupStartedAt;
    private LocalDateTime backupCompletedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
