package istad.co.databaseservice.app.backup.repository;

import istad.co.databaseservice.domain.DatabaseBackup;
import istad.co.databaseservice.domain.status.BackupStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DatabaseBackupRepository extends JpaRepository<DatabaseBackup, Long> {

    Page<DatabaseBackup> findByDatabaseInstanceIdOrderByCreatedAtDesc(
            Long databaseInstanceId, Pageable pageable);

    List<DatabaseBackup> findByDatabaseInstanceIdAndStatus(
            Long databaseInstanceId, BackupStatus status);

    List<DatabaseBackup> findByExpiresAtBeforeAndStatus(
            LocalDateTime expiresAt, BackupStatus status);
}

