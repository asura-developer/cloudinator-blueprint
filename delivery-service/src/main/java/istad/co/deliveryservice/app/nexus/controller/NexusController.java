package istad.co.deliveryservice.app.nexus.controller;

import istad.co.deliveryservice.app.nexus.service.NexusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;

@RestController
@RequestMapping("/api/v1/nexus")
@RequiredArgsConstructor
@Slf4j
public class NexusController {

    private final NexusService nexusService;

    @PostMapping("/upload-backup")
    public ResponseEntity<String> uploadBackup(
            @RequestParam String projectId,
            @RequestParam String databaseId,
            @RequestParam String fileName,
            @RequestPart("file") MultipartFile file) {
        try {
            // Create temporary file
            File tempFile = File.createTempFile("backup-", fileName);
            file.transferTo(tempFile);

            // Upload to Nexus
            String artifactPath = String.format("database-backups/project-%s/db-%s",
                    projectId, databaseId);

            String url = nexusService.uploadArtifactWithPath(
                    tempFile, artifactPath, fileName);

            // Cleanup
            tempFile.delete();

            return ResponseEntity.ok(url);
        } catch (Exception e) {
            log.error("Failed to upload backup", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Upload failed: " + e.getMessage());
        }
    }

    @GetMapping("/download-backup")
    public ResponseEntity<byte[]> downloadBackup(@RequestParam String artifactPath) {
        try {
            File file = nexusService.downloadArtifact(
                    artifactPath, "/tmp/backup-download-" + System.currentTimeMillis());

            byte[] data = Files.readAllBytes(file.toPath());

            // Cleanup
            file.delete();

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", "backup.sql");
            headers.setContentLength(data.length);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(data);
        } catch (Exception e) {
            log.error("Failed to download backup", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @DeleteMapping("/backup")
    public ResponseEntity<Void> deleteBackup(@RequestParam String artifactPath) {
        try {
            nexusService.deleteArtifact(artifactPath);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("Failed to delete backup", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}

