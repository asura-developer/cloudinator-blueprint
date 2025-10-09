package istad.co.databaseservice.app.database.dto;

import istad.co.databaseservice.domain.status.DatabaseStatus;
import istad.co.databaseservice.domain.status.DatabaseType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseInstanceDTO {
    private Long id;
    private String name;
    private Long projectId;
    private DatabaseType databaseType;
    private String databaseVersion;
    private DatabaseStatus status;
    private String connectionString;
    private String host;
    private Integer port;
    private String databaseName;
    private String username;
    private Integer storageSizeGb;
    private Boolean backupEnabled;
    private Integer backupRetentionDays;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
