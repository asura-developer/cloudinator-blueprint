package istad.co.databaseservice.app.database.dto;

import istad.co.databaseservice.domain.status.DatabaseType;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDatabaseRequest {

    @NotBlank(message = "Database name is required")
    @Pattern(regexp = "^[a-z0-9-]+$", message = "Database name must contain only lowercase letters, numbers, and hyphens")
    private String name;

    @NotNull(message = "Project ID is required")
    private Long projectId;

    @NotNull(message = "Database type is required")
    private DatabaseType databaseType;

    private String databaseVersion;

    @Min(value = 1, message = "Storage size must be at least 1GB")
    @Max(value = 1000, message = "Storage size cannot exceed 1000GB")
    private Integer storageSizeGb = 10;

    private String serviceName;

    private String pvcName;

    private Boolean backupEnabled = true;

    @Min(value = 1, message = "Backup retention must be at least 1 day")
    @Max(value = 365, message = "Backup retention cannot exceed 365 days")
    private Integer backupRetentionDays = 7;



}
