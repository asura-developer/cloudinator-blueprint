package istad.co.databaseservice.app.database.controller;

import istad.co.databaseservice.app.backup.dto.DatabaseBackupDTO;
import istad.co.databaseservice.app.database.dto.CreateDatabaseRequest;
import istad.co.databaseservice.app.database.dto.DatabaseInstanceDTO;
import istad.co.databaseservice.app.database.service.DatabaseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/databases")
@RequiredArgsConstructor
public class DatabaseController {

    private final DatabaseService databaseService;

    @PostMapping
    public ResponseEntity<DatabaseInstanceDTO> createDatabase(
            @Valid @RequestBody CreateDatabaseRequest request) {
        DatabaseInstanceDTO database = databaseService.createDatabase(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(database);
    }

    @GetMapping("/{id}")
    public ResponseEntity<DatabaseInstanceDTO> getDatabase(@PathVariable Long id) {
        DatabaseInstanceDTO database = databaseService.getDatabase(id);
        return ResponseEntity.ok(database);
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<Page<DatabaseInstanceDTO>> getProjectDatabases(
            @PathVariable Long projectId,
            Pageable pageable) {
        Page<DatabaseInstanceDTO> databases = databaseService.getProjectDatabases(projectId, pageable);
        return ResponseEntity.ok(databases);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDatabase(@PathVariable Long id) {
        databaseService.deleteDatabase(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/backups")
    public ResponseEntity<DatabaseBackupDTO> createBackup(@PathVariable Long id) {
        DatabaseBackupDTO backup = databaseService.createBackup(id);
        return ResponseEntity.status(HttpStatus.CREATED).body(backup);
    }

    @GetMapping("/{id}/backups")
    public ResponseEntity<Page<DatabaseBackupDTO>> getDatabaseBackups(
            @PathVariable Long id,
            Pageable pageable) {
        Page<DatabaseBackupDTO> backups = databaseService.getDatabaseBackups(id, pageable);
        return ResponseEntity.ok(backups);
    }

    @PostMapping("/backups/{backupId}/restore")
    public ResponseEntity<Void> restoreBackup(@PathVariable Long backupId) {
        databaseService.restoreBackup(backupId);
        return ResponseEntity.ok().build();
    }
}

