package istad.co.databaseservice.app.database.service;

import istad.co.databaseservice.app.backup.dto.DatabaseBackupDTO;
import istad.co.databaseservice.app.backup.repository.DatabaseBackupRepository;
import istad.co.databaseservice.app.client.KubernetesServiceClient;
import istad.co.databaseservice.app.client.NexusServiceClient;
import istad.co.databaseservice.app.database.dto.CreateDatabaseRequest;
import istad.co.databaseservice.app.database.dto.DatabaseInstanceDTO;
import istad.co.databaseservice.app.database.repository.DatabaseInstanceRepository;
import istad.co.databaseservice.domain.DatabaseBackup;
import istad.co.databaseservice.domain.DatabaseInstance;
import istad.co.databaseservice.domain.status.BackupStatus;
import istad.co.databaseservice.domain.status.BackupType;
import istad.co.databaseservice.domain.status.DatabaseStatus;
import istad.co.databaseservice.domain.status.DatabaseType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DatabaseService {

    private final DatabaseInstanceRepository databaseInstanceRepository;
    private final DatabaseBackupRepository databaseBackupRepository;
    private final KubernetesServiceClient kubernetesClient;
    private final NexusServiceClient nexusClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String DATABASE_EVENTS_TOPIC = "database-events";
    private static final String DEFAULT_NAMESPACE = "databases";

    @Transactional
    public DatabaseInstanceDTO createDatabase(CreateDatabaseRequest request) {
        log.info("Creating database: {} for project: {}", request.getName(), request.getProjectId());

        // Validate unique name per project
        if (databaseInstanceRepository.existsByProjectIdAndName(request.getProjectId(), request.getName())) {
            throw new IllegalArgumentException("Database with this name already exists for the project");
        }

        // Generate credentials
        String username = generateUsername(request.getName());
        String password = generatePassword();
        String databaseName = generateDatabaseName(request.getName());

        DatabaseInstance instance = DatabaseInstance.builder()
                .name(request.getName())
                .projectId(request.getProjectId())
                .databaseType(request.getDatabaseType())
                .databaseVersion(getDefaultVersion(request.getDatabaseType(), request.getDatabaseVersion()))
                .status(DatabaseStatus.CREATING)
                .databaseName(databaseName)
                .username(username)
                .password(password)
                .storageSizeGb(request.getStorageSizeGb())
                .backupEnabled(request.getBackupEnabled())
                .backupRetentionDays(request.getBackupRetentionDays())
                .namespace(DEFAULT_NAMESPACE)
                .serviceName(generateServiceName(request.getName()))
                .pvcName(generatePvcName(request.getName()))
                .build();

        instance = databaseInstanceRepository.save(instance);

        publishDatabaseEvent("database.creation.started", instance);

        // Async provisioning
        provisionDatabaseAsync(instance.getId());

        return mapToDTO(instance);
    }

    @Async("taskExecutor")
    public void provisionDatabaseAsync(Long databaseId) {
        try {
            provisionDatabase(databaseId);
        } catch (Exception e) {
            log.error("Database provisioning failed: {}", databaseId, e);
            handleProvisioningFailure(databaseId, e.getMessage());
        }
    }

    @Transactional
    protected void provisionDatabase(Long databaseId) {
        DatabaseInstance instance = databaseInstanceRepository.findById(databaseId)
                .orElseThrow(() -> new RuntimeException("Database instance not found"));

        try {
            Map<String, Object> config = buildDatabaseConfig(instance);

            kubernetesClient.deployDatabase(
                    instance.getNamespace(),
                    instance.getName(),
                    instance.getDatabaseType().toString(),
                    config
            );

            // Wait for database to be ready
            waitForDatabaseReady(instance);

            // Update connection details
            updateConnectionDetails(instance);

            instance.setStatus(DatabaseStatus.ACTIVE);
            databaseInstanceRepository.save(instance);

            publishDatabaseEvent("database.created", instance);
            log.info("Database provisioned successfully: {}", databaseId);

        } catch (Exception e) {
            throw new RuntimeException("Failed to provision database: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public DatabaseInstanceDTO getDatabase(Long id) {
        DatabaseInstance instance = databaseInstanceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Database not found"));
        return mapToDTO(instance);
    }

    @Transactional(readOnly = true)
    public Page<DatabaseInstanceDTO> getProjectDatabases(Long projectId, Pageable pageable) {
        return databaseInstanceRepository.findByProjectIdOrderByCreatedAtDesc(projectId, pageable)
                .map(this::mapToDTO);
    }

    @Transactional
    public void deleteDatabase(Long id) {
        log.info("Deleting database: {}", id);

        DatabaseInstance instance = databaseInstanceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Database not found"));

        if (instance.getStatus() == DatabaseStatus.DELETED) {
            throw new IllegalStateException("Database already deleted");
        }

        instance.setStatus(DatabaseStatus.DELETING);
        databaseInstanceRepository.save(instance);

        try {
            kubernetesClient.deleteDatabase(instance.getNamespace(), instance.getName());

            instance.setStatus(DatabaseStatus.DELETED);
            databaseInstanceRepository.save(instance);

            publishDatabaseEvent("database.deleted", instance);
            log.info("Database deleted successfully: {}", id);

        } catch (Exception e) {
            instance.setStatus(DatabaseStatus.ERROR);
            databaseInstanceRepository.save(instance);
            throw new RuntimeException("Failed to delete database: " + e.getMessage(), e);
        }
    }

    @Transactional
    public DatabaseBackupDTO createBackup(Long databaseId) {
        log.info("Creating backup for database: {}", databaseId);

        DatabaseInstance instance = databaseInstanceRepository.findById(databaseId)
                .orElseThrow(() -> new RuntimeException("Database not found"));

        if (instance.getStatus() != DatabaseStatus.ACTIVE) {
            throw new IllegalStateException("Cannot backup database in current state: " + instance.getStatus());
        }

        String backupName = generateBackupName(instance.getName());
        LocalDateTime expiresAt = LocalDateTime.now().plusDays(instance.getBackupRetentionDays());

        DatabaseBackup backup = DatabaseBackup.builder()
                .databaseInstance(instance)
                .backupName(backupName)
                .backupType(BackupType.MANUAL)
                .status(BackupStatus.CREATING)
                .backupStartedAt(LocalDateTime.now())
                .expiresAt(expiresAt)
                .build();

        backup = databaseBackupRepository.save(backup);

        publishBackupEvent("database.backup.started", backup);

        // Async backup process
        performBackupAsync(backup.getId());

        return mapBackupToDTO(backup);
    }

    @Async("taskExecutor")
    public void performBackupAsync(Long backupId) {
        try {
            performBackup(backupId);
        } catch (Exception e) {
            log.error("Backup failed: {}", backupId, e);
            handleBackupFailure(backupId, e.getMessage());
        }
    }

    @Transactional
    protected void performBackup(Long backupId) {
        DatabaseBackup backup = databaseBackupRepository.findById(backupId)
                .orElseThrow(() -> new RuntimeException("Backup not found"));

        DatabaseInstance instance = backup.getDatabaseInstance();

        try {
            // Execute backup based on database type
            byte[] backupData = executeDatabaseBackup(instance);

            // Upload to Nexus
            String nexusUrl = uploadBackupToNexus(instance, backup, backupData);

            backup.setNexusUrl(nexusUrl);
            backup.setFileSizeBytes((long) backupData.length);
            backup.setStatus(BackupStatus.COMPLETED);
            backup.setBackupCompletedAt(LocalDateTime.now());
            databaseBackupRepository.save(backup);

            publishBackupEvent("database.backup.completed", backup);
            log.info("Backup completed successfully: {}", backupId);

        } catch (Exception e) {
            throw new RuntimeException("Backup failed: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public Page<DatabaseBackupDTO> getDatabaseBackups(Long databaseId, Pageable pageable) {
        return databaseBackupRepository.findByDatabaseInstanceIdOrderByCreatedAtDesc(databaseId, pageable)
                .map(this::mapBackupToDTO);
    }

    @Transactional
    public void restoreBackup(Long backupId) {
        log.info("Restoring backup: {}", backupId);

        DatabaseBackup backup = databaseBackupRepository.findById(backupId)
                .orElseThrow(() -> new RuntimeException("Backup not found"));

        if (backup.getStatus() != BackupStatus.COMPLETED) {
            throw new IllegalStateException("Cannot restore incomplete backup");
        }

        DatabaseInstance instance = backup.getDatabaseInstance();

        instance.setStatus(DatabaseStatus.MAINTENANCE);
        databaseInstanceRepository.save(instance);

        try {
            // Download backup from Nexus
            byte[] backupData = downloadBackupFromNexus(backup);

            // Restore database
            restoreDatabaseFromBackup(instance, backupData);

            instance.setStatus(DatabaseStatus.ACTIVE);
            databaseInstanceRepository.save(instance);

            publishDatabaseEvent("database.restored", instance);
            log.info("Database restored successfully from backup: {}", backupId);

        } catch (Exception e) {
            instance.setStatus(DatabaseStatus.ERROR);
            databaseInstanceRepository.save(instance);
            throw new RuntimeException("Restore failed: " + e.getMessage(), e);
        }
    }

    // ==================== Helper Methods ====================

    private Map<String, Object> buildDatabaseConfig(DatabaseInstance instance) {
        Map<String, Object> config = new HashMap<>();
        config.put("databaseName", instance.getDatabaseName());
        config.put("username", instance.getUsername());
        config.put("password", instance.getPassword());
        config.put("storageSizeGb", instance.getStorageSizeGb());
        config.put("version", instance.getDatabaseVersion());
        config.put("serviceName", instance.getServiceName());
        config.put("pvcName", instance.getPvcName());
        return config;
    }

    private void waitForDatabaseReady(DatabaseInstance instance) throws InterruptedException {
        int maxRetries = 30;
        int retryDelay = 5000; // 5 seconds

        for (int i = 0; i < maxRetries; i++) {
            try {
                Map<String, Object> status = kubernetesClient.getDatabaseStatus(
                        instance.getNamespace(), instance.getName());

                if ("Ready".equals(status.get("status"))) {
                    return;
                }
            } catch (Exception e) {
                log.debug("Database not ready yet, attempt {}/{}", i + 1, maxRetries);
            }

            Thread.sleep(retryDelay);
        }

        throw new RuntimeException("Database failed to become ready within timeout");
    }

    private void updateConnectionDetails(DatabaseInstance instance) {
        String host = String.format("%s.%s.svc.cluster.local",
                instance.getServiceName(), instance.getNamespace());

        int port = getDefaultPort(instance.getDatabaseType());

        String connectionString = buildConnectionString(
                instance.getDatabaseType(),
                host,
                port,
                instance.getDatabaseName(),
                instance.getUsername(),
                instance.getPassword()
        );

        instance.setHost(host);
        instance.setPort(port);
        instance.setConnectionString(connectionString);
        databaseInstanceRepository.save(instance);
    }

    private String buildConnectionString(DatabaseType type, String host, int port,
                                         String dbName, String username, String password) {
        switch (type) {
            case POSTGRESQL:
                return String.format("postgresql://%s:%s@%s:%d/%s",
                        username, password, host, port, dbName);
            case MYSQL:
                return String.format("mysql://%s:%s@%s:%d/%s",
                        username, password, host, port, dbName);
            case MONGODB:
                return String.format("mongodb://%s:%s@%s:%d/%s",
                        username, password, host, port, dbName);
            case REDIS:
                return String.format("redis://:%s@%s:%d", password, host, port);
            default:
                throw new IllegalArgumentException("Unsupported database type");
        }
    }

    private byte[] executeDatabaseBackup(DatabaseInstance instance) {
        // This would execute actual backup commands via kubectl exec
        // For now, returning mock data
        log.info("Executing backup for database: {}", instance.getId());
        return new byte[1024]; // Mock backup data
    }

    private String uploadBackupToNexus(DatabaseInstance instance, DatabaseBackup backup,
                                       byte[] backupData) {
        // Implementation would convert byte[] to MultipartFile and upload
        log.info("Uploading backup to Nexus: {}", backup.getBackupName());
        return String.format("nexus://backups/project-%d/db-%d/%s",
                instance.getProjectId(), instance.getId(), backup.getBackupName());
    }

    private byte[] downloadBackupFromNexus(DatabaseBackup backup) {
        String artifactPath = extractArtifactPath(backup.getNexusUrl());
        return nexusClient.downloadBackup(artifactPath);
    }

    private void restoreDatabaseFromBackup(DatabaseInstance instance, byte[] backupData) {
        // This would execute actual restore commands via kubectl exec
        log.info("Restoring database from backup: {}", instance.getId());
    }

    private String extractArtifactPath(String nexusUrl) {
        return nexusUrl.replace("nexus://backups/", "");
    }

    private String generateUsername(String name) {
        return "user_" + name.replaceAll("[^a-z0-9]", "");
    }

    private String generatePassword() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private String generateDatabaseName(String name) {
        return "db_" + name.replaceAll("[^a-z0-9]", "");
    }

    private String generateServiceName(String name) {
        return name + "-svc";
    }

    private String generatePvcName(String name) {
        return name + "-pvc";
    }

    private String generateBackupName(String dbName) {
        return String.format("%s-backup-%d", dbName, System.currentTimeMillis());
    }

    private String getDefaultVersion(DatabaseType type, String requestedVersion) {
        if (requestedVersion != null) return requestedVersion;

        switch (type) {
            case POSTGRESQL: return "15";
            case MYSQL: return "8.0";
            case MONGODB: return "6.0";
            case REDIS: return "7.0";
            default: return "latest";
        }
    }

    private int getDefaultPort(DatabaseType type) {
        switch (type) {
            case POSTGRESQL: return 5432;
            case MYSQL: return 3306;
            case MONGODB: return 27017;
            case REDIS: return 6379;
            default: return 0;
        }
    }

    @Transactional
    protected void handleProvisioningFailure(Long databaseId, String errorMessage) {
        DatabaseInstance instance = databaseInstanceRepository.findById(databaseId)
                .orElseThrow(() -> new RuntimeException("Database instance not found"));

        instance.setStatus(DatabaseStatus.ERROR);
        databaseInstanceRepository.save(instance);

        publishDatabaseEvent("database.creation.failed", instance);
    }

    @Transactional
    protected void handleBackupFailure(Long backupId, String errorMessage) {
        DatabaseBackup backup = databaseBackupRepository.findById(backupId)
                .orElseThrow(() -> new RuntimeException("Backup not found"));

        backup.setStatus(BackupStatus.FAILED);
        backup.setBackupCompletedAt(LocalDateTime.now());
        databaseBackupRepository.save(backup);

        publishBackupEvent("database.backup.failed", backup);
    }

    private void publishDatabaseEvent(String eventType, DatabaseInstance instance) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventType", eventType);
        event.put("databaseId", instance.getId());
        event.put("projectId", instance.getProjectId());
        event.put("databaseType", instance.getDatabaseType().toString());
        event.put("status", instance.getStatus().toString());
        event.put("timestamp", LocalDateTime.now());

        kafkaTemplate.send(DATABASE_EVENTS_TOPIC, event);
        log.info("Published event: {} for database: {}", eventType, instance.getId());
    }

    private void publishBackupEvent(String eventType, DatabaseBackup backup) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventType", eventType);
        event.put("backupId", backup.getId());
        event.put("databaseId", backup.getDatabaseInstance().getId());
        event.put("backupType", backup.getBackupType().toString());
        event.put("status", backup.getStatus().toString());
        event.put("timestamp", LocalDateTime.now());

        kafkaTemplate.send(DATABASE_EVENTS_TOPIC, event);
    }

    private DatabaseInstanceDTO mapToDTO(DatabaseInstance instance) {
        return DatabaseInstanceDTO.builder()
                .id(instance.getId())
                .name(instance.getName())
                .projectId(instance.getProjectId())
                .databaseType(instance.getDatabaseType())
                .databaseVersion(instance.getDatabaseVersion())
                .status(instance.getStatus())
                .connectionString(instance.getConnectionString())
                .host(instance.getHost())
                .port(instance.getPort())
                .databaseName(instance.getDatabaseName())
                .username(instance.getUsername())
                .storageSizeGb(instance.getStorageSizeGb())
                .backupEnabled(instance.getBackupEnabled())
                .backupRetentionDays(instance.getBackupRetentionDays())
                .createdAt(instance.getCreatedAt())
                .updatedAt(instance.getUpdatedAt())
                .build();
    }

    private DatabaseBackupDTO mapBackupToDTO(DatabaseBackup backup) {
        return DatabaseBackupDTO.builder()
                .id(backup.getId())
                .databaseInstanceId(backup.getDatabaseInstance().getId())
                .backupName(backup.getBackupName())
                .backupType(backup.getBackupType())
                .status(backup.getStatus())
                .fileSizeBytes(backup.getFileSizeBytes())
                .nexusUrl(backup.getNexusUrl())
                .backupStartedAt(backup.getBackupStartedAt())
                .backupCompletedAt(backup.getBackupCompletedAt())
                .expiresAt(backup.getExpiresAt())
                .createdAt(backup.getCreatedAt())
                .build();
    }
}
